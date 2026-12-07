const assert = require('node:assert/strict');
const { spawn } = require('node:child_process');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { setTimeout: sleep } = require('node:timers/promises');

async function until(check, description, attempts = 60) {
  for (let i = 0; i < attempts; i++) {
    const result = await check();
    if (result) return result;
    await sleep(250);
  }
  throw new Error('Timed out waiting for ' + description);
}

async function browserTest() {
  const executable = process.argv[2];
  const dashboard = process.argv[3] || 'http://127.0.0.1:8080/';
  const password = process.env.INDOORNAV_SMOKE_ADMIN_PASSWORD;
  assert(executable && password, 'Pass a Chromium executable and a temporary smoke admin password.');
  const profile = fs.mkdtempSync(path.join(os.tmpdir(), 'indoornav-browser-'));
  const child = spawn(executable, ['--headless=new', '--remote-debugging-port=0',
    '--user-data-dir=' + profile, '--no-first-run', '--disable-background-networking', 'about:blank'],
  { windowsHide: true, stdio: ['ignore', 'ignore', 'pipe'] });
  let browserLog = '';
  child.stderr.on('data', chunk => { browserLog = (browserLog + chunk).slice(-2500); });
  const exited = new Promise(resolve => child.once('exit', resolve));
  let socket;
  try {
    const portfile = path.join(profile, 'DevToolsActivePort');
    const port = await until(() => fs.existsSync(portfile) && fs.readFileSync(portfile, 'utf8').split(/\r?\n/)[0],
      'Chromium DevTools');
    const response = await fetch('http://127.0.0.1:' + port + '/json/list');
    const target = (await response.json()).find(entry => entry.type === 'page');
    socket = new WebSocket(target.webSocketDebuggerUrl);
    await new Promise((resolve, reject) => {
      socket.addEventListener('open', resolve, { once: true });
      socket.addEventListener('error', reject, { once: true });
    });
    let next = 0;
    const waiting = new Map();
    socket.addEventListener('message', event => {
      const result = JSON.parse(event.data);
      const pending = waiting.get(result.id);
      if (!pending) return;
      waiting.delete(result.id);
      clearTimeout(pending.timeout);
      if (result.error) pending.reject(new Error(result.error.message));
      else pending.resolve(result.result);
    });
    const send = (method, params = {}) => new Promise((resolve, reject) => {
      const id = ++next;
      const timeout = setTimeout(() => {
        waiting.delete(id);
        reject(new Error("Timed out calling " + method));
      }, 15_000);
      waiting.set(id, { resolve, reject, timeout });
      socket.send(JSON.stringify({ id, method, params }));
    });
    const evaluate = async expression => {
      const result = await send('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true });
      if (result.exceptionDetails) throw new Error(result.exceptionDetails.exception?.description || result.exceptionDetails.text);
      return result.result.value;
    };
    const set = data => 'Object.entries(' + JSON.stringify(data) + ').forEach(([id, value]) => document.getElementById(id).value = value);';
    await send('Page.navigate', { url: dashboard });
    await until(async () => {
      try { return await evaluate('typeof isDemoMode !== "undefined" && isDemoMode && !!currentFloor && graphNodes.length > 0'); }
      catch (error) { if (!/context|Cannot find/i.test(String(error))) throw error; return false; }
    }, 'demo floor');
    assert.equal(await evaluate('getComputedStyle(document.getElementById("tab-admin")).display'), 'none');
    const styles = await evaluate('Array.from(document.styleSheets, sheet => sheet.href).filter(Boolean)');
    assert.deepEqual(styles.map(href => new URL(href).pathname), [
      '/css/dashboard.css', '/css/fontawesome.min.css', '/css/solid.min.css'
    ]);
    await evaluate(set({ 'auth-user': 'admin', 'auth-pass': password }) + 'login()');
    assert.match(await evaluate('document.getElementById("auth-label").textContent'), /ROLE_ADMIN/);
    await evaluate('retrainModel()');
    assert.equal(await evaluate('document.getElementById("stat-ml-status").textContent'), 'KNN (k=3)');
    await evaluate('calculateRoute()');
    assert.equal(await evaluate('currentPath.length > 0'), true);
    await evaluate('updateMode(false); refreshAllData()');
    await evaluate(set({ 'new-bld-name': 'Browser fixture', 'new-bld-addr': 'Disposable smoke environment' }) + 'createBuilding()');
    assert.equal(await evaluate('buildings[0].name'), 'Browser fixture');
    await evaluate(set({ 'new-flr-name': 'Browser floor', 'new-flr-num': '2' }) + 'createFloor()');
    assert.equal(await evaluate('currentFloor.floorName'), 'Browser floor');
    await evaluate(set({ 'new-rm-num': '301', 'new-rm-name': 'Browser Lab', 'new-rm-cx': '8', 'new-rm-cy': '9',
      'new-rm-w': '4', 'new-rm-h': '5', 'new-rm-dx': '8', 'new-rm-dy': '6' }) + 'createRoom()');
    assert.equal(await evaluate('rooms[0].doorY'), 6);
    await evaluate(set({ 'edit-kind': 'room' }) + 'renderRecordEditor()');
    await evaluate('document.getElementById("record-editor").elements.namedItem("roomName").value = "Updated Lab";'
      + 'saveRecord({preventDefault() {}, currentTarget: document.getElementById("record-editor")})');
    assert.equal(await evaluate('rooms[0].roomName'), 'Updated Lab');
    await evaluate(set({ 'new-rp-code': 'BP1', 'new-rp-x': '5', 'new-rp-y': '6' }) + 'createRefPoint()');
    assert.equal(await evaluate('refPoints[0].pointCode'), 'BP1');
    await evaluate(set({ 'new-node-code': 'BN1', 'new-node-x': '4', 'new-node-y': '6' }) + 'createNode()');
    await evaluate(set({ 'new-node-code': 'BN2', 'new-node-x': '8', 'new-node-y': '6' })
      + 'document.getElementById("new-node-room").value = rooms[0].id; createNode()');
    assert.equal(await evaluate('graphNodes.some(node => node.associatedRoomId === rooms[0].id)'), true);
    await evaluate('document.getElementById("new-edge-src").value = graphNodes[0].id;'
      + 'document.getElementById("new-edge-tgt").value = graphNodes[1].id;'
      + 'document.getElementById("new-edge-dist").value = "4"; createEdge()');
    assert.equal(await evaluate('graphEdges.length'), 1);
    await evaluate('applyRecordChange(editorKinds.edge, graphEdges[0], "PUT", {...graphEdges[0], distanceMeters: 5, demo: false})');
    assert.equal(await evaluate('graphEdges[0].distanceMeters'), 5);
    for (const [kind, records] of [['edge', 'graphEdges'], ['node', 'graphNodes'], ['node', 'graphNodes'],
      ['point', 'refPoints'], ['room', 'rooms'], ['floor', 'floors'], ['building', 'buildings']]) {
      const before = await evaluate(records + '.length');
      await evaluate('applyRecordChange(editorKinds.' + kind + ', ' + records + '[0], "DELETE")');
      assert.equal(await evaluate(records + '.length'), before - 1, kind + ' deletion');
    }
    await evaluate('logout();');
    assert.equal(await evaluate('sessionStorage.getItem("indoornav_auth")'), null);
    await evaluate(set({ 'new-bld-name': 'Unauthorized write' }) + 'createBuilding()');
    assert.match(await evaluate('document.getElementById("global-alert").textContent'), /401|Unauthorized/);
    console.log('PASS Chromium styling, Demo Mode, login/logout, scoped demo training and route, building/floor/room/reference-point/graph creation and deletion, room and edge edits, and unauthorized write.');
  } catch (error) {
    if (browserLog) console.error(browserLog);
    throw error;
  } finally {
    if (socket && socket.readyState === WebSocket.OPEN) {
      socket.send(JSON.stringify({ id: 999999, method: 'Browser.close' }));
      await Promise.race([exited, sleep(2500)]);
      socket.close();
    }
    child.kill();
    await Promise.race([exited, sleep(1000)]);
    try {
      const resolved = fs.realpathSync(profile);
      const temporary = fs.realpathSync(os.tmpdir());
      if (path.dirname(resolved) === temporary && path.basename(resolved).startsWith('indoornav-browser-')) {
        fs.rmSync(resolved, { recursive: true, force: true, maxRetries: 3, retryDelay: 200 });
      }
    } catch (error) {
      console.warn('Temporary Chromium profile cleanup: ' + error.message);
    }
  }
}

browserTest().catch(error => { console.error(error); process.exitCode = 1; });
