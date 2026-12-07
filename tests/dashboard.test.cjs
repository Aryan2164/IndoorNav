const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const test = require('node:test');
const vm = require('node:vm');

const file = path.join(__dirname, '..', 'springboot-backend', 'src', 'main', 'resources', 'static', 'index.html');
const source = fs.readFileSync(file, 'utf8').match(/<script>\s*([\s\S]*?)<\/script>/)[1];

function element() {
  return {
    options: [], value: '', textContent: '', disabled: false,
    add(option) { this.options.push(option); if (this.options.length === 1) this.value = option.value; },
    append() {}, appendChild(option) { this.add(option); },
    replaceChildren() { this.options = []; this.value = ''; },
    getContext: () => ({}), addEventListener() {},
    classList: { add() {}, remove() {}, toggle() {} },
  };
}

function page() {
  const nodes = new Map();
  const storage = new Map();
  const document = {
    getElementById(id) {
      if (!nodes.has(id)) nodes.set(id, element());
      return nodes.get(id);
    },
    createElement: element
  };
  document.getElementById('edit-kind').value = 'building';
  const context = vm.createContext({
    document, console, Option: class { constructor(text, value) { this.textContent = text; this.value = String(value); } },
    sessionStorage: { getItem: key => storage.get(key), setItem: (key, value) => storage.set(key, value),
      removeItem: key => storage.delete(key) },
    window: { location: { protocol: 'http:', origin: 'http://localhost:8080' }, addEventListener() {} },
    btoa: data => Buffer.from(data).toString('base64')
  });
  const run = code => vm.runInContext(code, context);
  run(source);
  return { run, context, document, storage };
}

test('dashboard detects a demo-only initial selection and preserves explicit real mode', async () => {
  const { run, context, document } = page();
  const calls = [];
  context.apiFetch = async target => {
    calls.push(target);
    return target.endsWith('true') ? [{ id: 1, name: '<b>Demo</b>' }] : [];
  };
  context.onBuildingChanged = async () => {};
  await run('loadBuildings(true)');
  assert.equal(run('isDemoMode'), true);
  assert.equal(document.getElementById('select-building').options[0].textContent, '<b>Demo</b>');
  run('updateMode(false)');
  await run('loadBuildings()');
  assert.equal(run('isDemoMode'), false);
  assert.deepEqual(calls, ['/api/buildings?isDemo=false', '/api/buildings?isDemo=true', '/api/buildings?isDemo=false']);
});

test('dashboard signs in, sends Basic Auth to Spring, and clears credentials on logout', async () => {
  const { run, context, document, storage } = page();
  document.getElementById('auth-user').value = 'admin';
  document.getElementById('auth-pass').value = 'example-pass';
  context.fetch = async (target, options) => {
    assert.match(target, /^http:\/\/localhost:8080\/api\//);
    assert.equal(options.headers.Authorization, 'Basic ' + Buffer.from('admin:example-pass').toString('base64'));
    return { ok: true, status: 200, json: async () => ({ username: 'admin', roles: ['ROLE_ADMIN'] }) };
  };
  await run('login()');
  assert.equal(storage.has('indoornav_auth'), true);
  await run('apiFetch("/api/buildings")');
  run('logout()');
  assert.equal(storage.has('indoornav_auth'), false);
  assert.equal(document.getElementById('auth-label').textContent, 'Admin Login');
});

test('record editor targets the selected entity and preserves its scope on update', async () => {
  const { run, context, document } = page();
  document.getElementById('edit-kind').value = 'room';
  document.getElementById('edit-record').value = '12';
  run('currentFloor = {id: 5}; rooms = [{id: 12, floorId: 5, roomName: "Old"}];');
  context.apiFetch = async (target, options) => {
    assert.equal(target, '/api/rooms/12');
    assert.equal(options.method, 'PUT');
    const payload = JSON.parse(options.body);
    assert.equal(payload.floorId, 5);
    assert.equal(payload.roomName, 'Renamed');
    assert.equal(payload.doorX, 8);
  };
  context.onFloorChanged = async () => {};
  context.editEvent = {
    preventDefault() {},
    currentTarget: { elements: { namedItem(key) {
      return { value: key === 'roomName' ? 'Renamed' : '', valueAsNumber: key === 'doorX' ? 8 : 4 };
    } } }
  };
  await run('saveRecord(editEvent)');
  assert.equal(document.getElementById('global-alert').textContent, 'Record saved.');
});

test('no-route response clears route state and reports the backend reason', async () => {
  const { run, context, document } = page();
  run('currentFloor = {id: 5}; currentPath = [{x: 1, y: 1}];');
  document.getElementById('select-start').value = '1';
  document.getElementById('select-dest').value = '2';
  context.drawMap = () => {};
  context.apiFetch = async () => ({ pathFound: false, message: 'Disconnected graph' });
  await run('calculateRoute()');
  assert.equal(run('currentPath.length'), 0);
  assert.equal(document.getElementById('global-alert').textContent, 'Route failed: Disconnected graph');
});

test('switching mode invalidates an in-flight building request', async () => {
  const { run, context, document } = page();
  let resolveOld;
  context.apiFetch = () => new Promise(resolve => { resolveOld = resolve; });
  context.refreshAllData = async () => {};
  context.drawMap = () => {};
  const oldRequest = run('loadBuildings()');
  run('setMode(true)');
  resolveOld([{ id: 27, name: 'Prior mode' }]);
  await oldRequest;
  assert.equal(run('buildings.length'), 0);
  assert.equal(document.getElementById('select-building').options.length, 0);
});

test('dimension update retains the floor plan image and scale', async () => {
  const { run, context, document } = page();
  run('currentFloor = {id: 5, buildingId: 2, floorNumber: 1, floorName: "Five", mapImageUrl: "/plan.png", gridScalePixelsPerMeter: 12};');
  document.getElementById('new-flr-w').value = '40';
  document.getElementById('new-flr-h').value = '25';
  context.apiFetch = async (target, options) => {
    assert.equal(target, '/api/floors/5');
    assert.deepEqual(JSON.parse(options.body), {buildingId: 2, floorNumber: 1, floorName: 'Five',
      widthMeters: 40, heightMeters: 25, mapImageUrl: '/plan.png', gridScalePixelsPerMeter: 12});
  };
  context.onBuildingChanged = async () => {};
  await run('updateFloorDims()');
  assert.equal(document.getElementById('global-alert').textContent, 'Floor dimensions updated.');
});

test('training submits the selected K and refreshes status from the active model', async () => {
  const { run, context, document } = page();
  const selector = fs.readFileSync(file, 'utf8').match(/<select id="train-k"[^>]*>([\s\S]*?)<\/select>/)[1];
  assert.deepEqual([...selector.matchAll(/value="(\d+)"/g)].map(match => Number(match[1])), [1, 3, 5, 7, 9]);
  assert.match(selector, /value="3" selected/);
  document.getElementById('train-k').value = '7';
  run('currentFloor = {id: 4}');
  context.showAlert = () => {};
  context.loadModelVersions = async () => {};
  let sentK;
  context.apiFetch = async (target, options) => {
    if (target === '/api/ml/train') {
      sentK = JSON.parse(options.body).kNeighbors;
      return {metrics: {k_neighbors: 7}};
    }
    if (target === '/api/ml/status?floorId=4') return {model_loaded: true, k_neighbors: 7};
    return [];
  };
  await run('retrainModel()');
  assert.equal(sentK, 7);
  assert.equal(document.getElementById('stat-ml-status').textContent, 'KNN (k=7)');
});
