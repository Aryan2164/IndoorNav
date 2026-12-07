package com.indoornav.backend.config;

import com.indoornav.backend.entity.*;
import com.indoornav.backend.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;

/**
 * DataInitializer — seeds demo data on first startup.
 *
 * SAFE PROFILES  : h2, demo
 *   Auto-seeds the fictional "Tech Innovation Hub" building + rooms + reference
 *   points + navigation graph so that the H2 dev environment and explicit demo
 *   deployments are immediately usable.
 *
 * PRODUCTION PROFILE (mysql, prod, or any unlisted profile)
 *   The initializer does NOTHING.  Production data must be managed via
 *   Flyway migrations and explicit SQL scripts — never by auto-seeding.
 *   This prevents demo data from silently appearing in a real database.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    /** Profiles that allow automatic demo seeding. */
    private static final List<String> DEMO_SAFE_PROFILES = List.of("h2", "demo");

    private final Environment env;
    private final BuildingRepository       buildingRepository;
    private final FloorRepository          floorRepository;
    private final RoomRepository           roomRepository;
    private final ReferencePointRepository referencePointRepository;
    private final WifiAccessPointRepository wapRepository;
    private final NavigationNodeRepository nodeRepository;
    private final NavigationEdgeRepository edgeRepository;

    public DataInitializer(
            Environment env,
            BuildingRepository buildingRepository,
            FloorRepository floorRepository,
            RoomRepository roomRepository,
            ReferencePointRepository referencePointRepository,
            WifiAccessPointRepository wapRepository,
            NavigationNodeRepository nodeRepository,
            NavigationEdgeRepository edgeRepository
    ) {
        this.env = env;
        this.buildingRepository       = buildingRepository;
        this.floorRepository          = floorRepository;
        this.roomRepository           = roomRepository;
        this.referencePointRepository = referencePointRepository;
        this.wapRepository            = wapRepository;
        this.nodeRepository           = nodeRepository;
        this.edgeRepository           = edgeRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        // ── Profile guard ─────────────────────────────────────────────────────
        String[] activeProfiles = env.getActiveProfiles();
        boolean isDemoSafe = Arrays.stream(activeProfiles)
                .anyMatch(DEMO_SAFE_PROFILES::contains);

        if (!isDemoSafe || !env.getProperty("spring.datasource.url", "").startsWith("jdbc:h2:")) {
            log.info("DataInitializer: demo seeding requires H2 and one of {}. Active profiles: {}. " +
                     "Skipping automatic demo seeding. Manage production data via Flyway migrations.",
                     DEMO_SAFE_PROFILES, Arrays.toString(activeProfiles));
            return;
        }

        // ── Skip if already seeded ────────────────────────────────────────────
        if (buildingRepository.count() > 0) {
            log.info("DataInitializer: database already contains {} building(s). Skipping re-seed.",
                     buildingRepository.count());
            return;
        }

        log.info("DataInitializer: seeding DEMO dataset into {} profile database...",
                 Arrays.toString(activeProfiles));

        // ── 1. Building ───────────────────────────────────────────────────────
        Building b = new Building("[DEMO] Tech Innovation Hub",
                "Academic & Computer Science Research Center", "Campus Green Block B", 1);
        b.setDemo(true);
        b = buildingRepository.save(b);

        // ── 2. Floor ──────────────────────────────────────────────────────────
        Floor f = new Floor(b, 1, "Floor 1 - Main Floor", 60.0, 40.0);
        f.setGridScalePixelsPerMeter(20.0);
        f.setDemo(true);
        f = floorRepository.save(f);

        // ── 3. Rooms ──────────────────────────────────────────────────────────
        Room r1 = createRoom(f, "ENTRANCE",  "[DEMO] Main Building Entrance",    "ENTRANCE",  5.0,  20.0, 6.0,  4.0,  5.0,  20.0, "Main automated double doors and security checkpoint");
        Room r2 = createRoom(f, "RECEPTION", "[DEMO] Reception and Helpdesk",    "RECEPTION", 14.0, 20.0, 8.0,  4.0,  14.0, 20.0, "Information desk, visitor check-in, and waiting area");
        Room r3 = createRoom(f, "ROOM-101",  "[DEMO] Room 101 - Seminar Hall",   "CLASSROOM", 22.0, 30.0, 14.0, 12.0, 22.0, 22.0, "120-seat tiered lecture hall with audiovisual systems");
        Room r4 = createRoom(f, "ROOM-102",  "[DEMO] Room 102 - Faculty Lounge", "OFFICE",    36.0, 30.0, 10.0, 12.0, 36.0, 22.0, "Faculty meeting room, quiet working desks, and coffee bar");
        Room r5 = createRoom(f, "LAB-103",   "[DEMO] Advanced AI Laboratory",    "LAB",       50.0, 30.0, 14.0, 12.0, 50.0, 22.0, "High-performance GPU cluster, robotics testbed, and research bay");
        Room r6 = createRoom(f, "STAIRS-N",  "[DEMO] North Staircase & Fire Exit","STAIRS",   36.0, 11.0, 10.0, 10.0, 36.0, 18.0, "Emergency stairwell and access to upper floors");
        Room r7 = createRoom(f, "RESTROOM",  "[DEMO] Restrooms & Utility Area",  "RESTROOM",  15.0, 11.0, 10.0, 10.0, 15.0, 18.0, "Restroom facilities and accessible utility rooms");
        roomRepository.saveAll(List.of(r1, r2, r3, r4, r5, r6, r7));

        // ── 4. Reference Points ───────────────────────────────────────────────
        referencePointRepository.saveAll(List.of(
            createRefPoint(f, "P1",  5.0,  20.0, "[DEMO] Main Entrance Lobby"),
            createRefPoint(f, "P2",  14.0, 20.0, "[DEMO] Reception Counter Area"),
            createRefPoint(f, "P3",  22.0, 20.0, "[DEMO] Main Corridor West near Room 101"),
            createRefPoint(f, "P4",  36.0, 20.0, "[DEMO] Main Corridor Central near Stairs"),
            createRefPoint(f, "P5",  50.0, 20.0, "[DEMO] Main Corridor East near AI Lab"),
            createRefPoint(f, "P6",  22.0, 30.0, "[DEMO] Room 101 - Seminar Hall Center"),
            createRefPoint(f, "P7",  36.0, 30.0, "[DEMO] Room 102 - Faculty Lounge Center"),
            createRefPoint(f, "P8",  50.0, 30.0, "[DEMO] Advanced AI Laboratory Center"),
            createRefPoint(f, "P9",  36.0, 11.0, "[DEMO] North Staircase Landing 1st Floor"),
            createRefPoint(f, "P10", 15.0, 11.0, "[DEMO] Restroom and Utility Hallway")
        ));

        // ── 5. Access Points (demo BSSIDs) ────────────────────────────────────
        wapRepository.saveAll(List.of(
            createWap("00:11:22:33:44:01", "IndoorNav-AP1-Entrance", 2412, b.getId(), f.getId(), 5.0,  20.0),
            createWap("00:11:22:33:44:02", "IndoorNav-AP2-West",     2437, b.getId(), f.getId(), 22.0, 20.0),
            createWap("00:11:22:33:44:03", "IndoorNav-AP3-Center",   5180, b.getId(), f.getId(), 36.0, 20.0),
            createWap("00:11:22:33:44:04", "IndoorNav-AP4-East",     5240, b.getId(), f.getId(), 50.0, 20.0),
            createWap("00:11:22:33:44:05", "IndoorNav-AP5-Seminar",  2462, b.getId(), f.getId(), 22.0, 30.0),
            createWap("00:11:22:33:44:06", "IndoorNav-AP6-Lab",      5745, b.getId(), f.getId(), 50.0, 30.0)
        ));

        // ── 6. Navigation Nodes ───────────────────────────────────────────────
        NavigationNode n1  = createNode(f, "N1",  "ENTRANCE",  5.0,  20.0, "[DEMO] Main Entrance Waypoint",   r1.getId());
        NavigationNode n2  = createNode(f, "N2",  "CORRIDOR",  14.0, 20.0, "[DEMO] Reception Corridor",       r2.getId());
        NavigationNode n3  = createNode(f, "N3",  "CORRIDOR",  22.0, 20.0, "[DEMO] West Corridor Junction",   null);
        NavigationNode n4  = createNode(f, "N4",  "CORRIDOR",  36.0, 20.0, "[DEMO] Central Corridor Junction",null);
        NavigationNode n5  = createNode(f, "N5",  "CORRIDOR",  50.0, 20.0, "[DEMO] East Corridor Junction",   null);
        NavigationNode n6  = createNode(f, "N6",  "ROOM_DOOR", 22.0, 22.0, "[DEMO] Room 101 Doorway",         r3.getId());
        NavigationNode n7  = createNode(f, "N7",  "ROOM_DOOR", 36.0, 22.0, "[DEMO] Room 102 Doorway",         r4.getId());
        NavigationNode n8  = createNode(f, "N8",  "ROOM_DOOR", 50.0, 22.0, "[DEMO] AI Lab Doorway",           r5.getId());
        NavigationNode n9  = createNode(f, "N9",  "ROOM_DOOR", 36.0, 18.0, "[DEMO] Stairs Doorway",           r6.getId());
        NavigationNode n10 = createNode(f, "N10", "ROOM_DOOR", 15.0, 18.0, "[DEMO] Restroom Doorway",         r7.getId());
        NavigationNode n11 = createNode(f, "N11", "CORRIDOR",  22.0, 30.0, "[DEMO] Inside Room 101 Center",   r3.getId());
        NavigationNode n12 = createNode(f, "N12", "CORRIDOR",  36.0, 30.0, "[DEMO] Inside Room 102 Center",   r4.getId());
        NavigationNode n13 = createNode(f, "N13", "CORRIDOR",  50.0, 30.0, "[DEMO] Inside AI Lab Center",     r5.getId());
        NavigationNode n14 = createNode(f, "N14", "STAIRS",    36.0, 11.0, "[DEMO] Inside Staircase",         r6.getId());
        NavigationNode n15 = createNode(f, "N15", "CORRIDOR",  15.0, 11.0, "[DEMO] Inside Restroom",          r7.getId());
        nodeRepository.saveAll(List.of(n1, n2, n3, n4, n5, n6, n7, n8, n9, n10, n11, n12, n13, n14, n15));

        // ── 7. Navigation Edges ───────────────────────────────────────────────
        List<NavigationEdge> demoEdges = List.of(
            new NavigationEdge(n1,  n2,  9.0,  true, true),
            new NavigationEdge(n2,  n3,  8.0,  true, true),
            new NavigationEdge(n3,  n4,  14.0, true, true),
            new NavigationEdge(n4,  n5,  14.0, true, true),
            new NavigationEdge(n2,  n10, 2.2,  true, true),
            new NavigationEdge(n10, n15, 7.0,  true, true),
            new NavigationEdge(n3,  n6,  2.0,  true, true),
            new NavigationEdge(n6,  n11, 8.0,  true, true),
            new NavigationEdge(n4,  n7,  2.0,  true, true),
            new NavigationEdge(n7,  n12, 8.0,  true, true),
            new NavigationEdge(n4,  n9,  2.0,  true, false),
            new NavigationEdge(n9,  n14, 7.0,  true, false),
            new NavigationEdge(n5,  n8,  2.0,  true, true),
            new NavigationEdge(n8,  n13, 8.0,  true, true)
        );
        demoEdges.forEach(edge -> edge.setDemo(true));
        edgeRepository.saveAll(demoEdges);

        log.info("DataInitializer: DEMO dataset seeded successfully ({} profile).",
                 Arrays.toString(activeProfiles));
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private Room createRoom(Floor f, String num, String name, String type,
                            double cx, double cy, double w, double h,
                            double dx, double dy, String desc) {
        Room r = new Room();
        r.setFloor(f);
        r.setRoomNumber(num);
        r.setRoomName(name);
        r.setRoomType(type);
        r.setCenterX(cx);
        r.setCenterY(cy);
        r.setWidthMeters(w);
        r.setHeightMeters(h);
        r.setDoorX(dx);
        r.setDoorY(dy);
        r.setDescription(desc);
        r.setDemo(true);
        return r;
    }

    private ReferencePoint createRefPoint(Floor f, String code, double x, double y, String desc) {
        ReferencePoint p = new ReferencePoint();
        p.setFloor(f);
        p.setPointCode(code);
        p.setXCoordinate(x);
        p.setYCoordinate(y);
        p.setDescription(desc);
        p.setActive(true);
        p.setDemo(true);
        return p;
    }

    private WifiAccessPoint createWap(String bssid, String ssid, int freq,
                                      Long bId, Long fId, double x, double y) {
        WifiAccessPoint wap = new WifiAccessPoint();
        wap.setBssid(bssid);
        wap.setSsid(ssid);
        wap.setFrequencyMhz(freq);
        wap.setBuildingId(bId);
        wap.setFloorId(fId);
        wap.setEstimatedX(x);
        wap.setEstimatedY(y);
        wap.setDemo(true);
        return wap;
    }

    private NavigationNode createNode(Floor f, String code, String type,
                                      double x, double y, String label, Long roomId) {
        NavigationNode n = new NavigationNode();
        n.setFloor(f);
        n.setNodeCode(code);
        n.setNodeType(type);
        n.setXCoordinate(x);
        n.setYCoordinate(y);
        n.setLabel(label);
        n.setAssociatedRoomId(roomId);
        n.setDemo(true);
        return n;
    }
}
