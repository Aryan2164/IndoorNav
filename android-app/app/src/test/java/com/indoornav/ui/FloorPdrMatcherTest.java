package com.indoornav.ui;

import com.indoornav.model.NavigationNode;
import com.indoornav.model.NavigationEdge;
import org.junit.Test;
import java.util.List;
import static org.junit.Assert.*;

public class FloorPdrMatcherTest {
    @Test public void appliesManualHeadingAlignmentInMapCoordinates() {
        NavigationNode a = node(1, 0, 0), b = node(2, 0, 4);
        FloorPdrMatcher matcher = new FloorPdrMatcher(List.of(a, b), List.of(edge(1, 1, 2, true)));
        matcher.start(a);
        double alignment = FloorPdrMatcher.alignment(0, matcher.outgoing(a).get(0));
        assertTrue(matcher.move(0, 1, alignment));
        assertEquals(0, matcher.x(), 0.0001);
        assertEquals(1, matcher.y(), 0.0001);
    }

    @Test public void rejectsParallelDisconnectedEdgeAndOnlyTurnsAtConnectedJunction() {
        NavigationNode a = node(1, 0, 0), b = node(2, 2, 0), c = node(3, 2, 2);
        NavigationNode d = node(4, 0, 0.5), e = node(5, 2, 0.5);
        FloorPdrMatcher matcher = new FloorPdrMatcher(List.of(a, b, c, d, e),
                List.of(edge(1, 1, 2, true), edge(2, 2, 3, false), edge(3, 4, 5, true)));
        matcher.start(a);
        assertTrue(matcher.move(1, 0, 0));
        assertFalse(matcher.move(0, -1, 0));
        assertEquals(1, matcher.x(), 0.0001);
        assertEquals(0, matcher.y(), 0.0001);
        assertTrue(matcher.move(1, 0, 0));
        assertTrue(matcher.move(0, -1, 0));
        assertFalse(matcher.move(0, 1, 0));
        assertEquals(2, matcher.x(), 0.0001);
        assertEquals(1, matcher.y(), 0.0001);
    }

    @Test public void aTurnConsumesDistanceToTheJunctionFirst() {
        NavigationNode a = node(1, 0, 0), b = node(2, 2, 0), c = node(3, 2, 2);
        FloorPdrMatcher matcher = new FloorPdrMatcher(List.of(a, b, c),
                List.of(edge(1, 1, 2, true), edge(2, 2, 3, true)));
        matcher.start(a);
        assertTrue(matcher.move(1.8, 0, 0));
        assertTrue(matcher.move(0, -1, 0));
        assertEquals(2, matcher.x(), 0.0001);
        assertEquals(0.8, matcher.y(), 0.0001);
    }

    @Test public void navigationWaitsForBaselineThenMovesOnFirstMeasuredStep() {
        NavigationNode from = node(1, 4, 4), to = node(2, 7, 4);
        FloorPdrMatcher matcher = new FloorPdrMatcher(List.of(from, to), List.of(edge(1, 1, 2, true)));
        PdrTrack track = new PdrTrack();
        assertFalse(track.startWithBaseline(10, 0.7));
        assertFalse(track.counter(105, 20, (x, y) -> fail("Baseline is not a step")));
        track.heading(25, 90);
        assertTrue(track.startWithBaseline(25, 0.7));
        matcher.start(from);
        double alignment = FloorPdrMatcher.alignment(90, matcher.outgoing(from).get(0));
        assertTrue(track.counter(106, 30, (x, y) -> assertTrue(matcher.move(x, y, alignment))));
        assertEquals(1, track.steps());
        assertEquals(0.7, track.x(), 0.0001);
        assertEquals(4.7, matcher.x(), 0.0001);
        assertEquals(4, matcher.y(), 0.0001);
    }

    @Test public void alignsAt302AndTurnsToward306BeforeTheCorridorNode() {
        // Synthetic corridor with the reported entrance coordinate for Room 302.
        NavigationNode room302 = node(302, 2.5, 4);
        NavigationNode junction = node(10, 2.5, 3);
        NavigationNode room306 = node(306, 5, 3);
        FloorPdrMatcher matcher = new FloorPdrMatcher(List.of(room302, junction, room306),
                List.of(edge(1, 302, 10, false), edge(2, 10, 306, true)));
        matcher.start(room302);
        double magneticEntranceHeading = 172.6;
        double alignment = FloorPdrMatcher.alignment(magneticEntranceHeading, matcher.outgoing(room302).get(0));
        assertEquals(0, FloorPdrMatcher.mapBearing(magneticEntranceHeading, alignment), 0.0001);

        double entrance = Math.toRadians(magneticEntranceHeading);
        assertFalse(matcher.move(-.55 * Math.sin(entrance), -.55 * Math.cos(entrance), alignment));
        assertEquals(4, matcher.y(), 0);
        assertTrue(matcher.move(.55 * Math.sin(entrance), .55 * Math.cos(entrance), alignment));
        assertEquals(3.45, matcher.y(), 0.0001);

        // The turn begins 0.45 m before the junction. Only 0.25 m of this step remains after the corner.
        double turn = Math.toRadians(magneticEntranceHeading + 90);
        assertTrue(matcher.move(.7 * Math.sin(turn), .7 * Math.cos(turn), alignment));
        assertEquals(2.75, matcher.x(), 0.0001);
        assertEquals(3, matcher.y(), 0.0001);
        assertTrue(matcher.move(.7 * Math.sin(turn), .7 * Math.cos(turn), alignment));
        assertEquals(3.45, matcher.x(), 0.0001);
    }

    @Test public void advancesAcrossShortEntranceAndReversesOnlyOnConnectedTwoWayEdges() {
        NavigationNode entrance = node(302, 2.5, 4), corridor = node(20, 2.5, 3.8), end = node(306, 2.5, 2);
        FloorPdrMatcher matcher = new FloorPdrMatcher(List.of(entrance, corridor, end),
                List.of(edge(1, 302, 20, true), edge(2, 20, 306, true)));
        matcher.start(entrance);
        assertFalse(matcher.move(.9, 0, 0));
        assertTrue(matcher.move(0, .9, 0));
        assertEquals(3.1, matcher.y(), .0001);
        assertTrue(matcher.move(0, -.9, 0));
        assertEquals(4, matcher.y(), .0001);
        assertEquals(2.5, matcher.x(), .0001);
    }

    private static NavigationNode node(long id, double x, double y) {
        return new NavigationNode(id, "" + id, "WAYPOINT", x, y, "" + id, null);
    }

    private static NavigationEdge edge(long id, long from, long to, boolean twoWay) {
        return new NavigationEdge(id, from, to, 2, twoWay, true);
    }
}
