package com.indoornav.ui;

import com.indoornav.model.NavigationEdge;
import com.indoornav.model.NavigationNode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class FloorPdrMatcher {
    static final class Segment {
        final NavigationNode from, to;
        final double length, ux, uy;

        Segment(NavigationNode from, NavigationNode to) {
            this.from = from;
            this.to = to;
            double dx = to.getX() - from.getX(), dy = to.getY() - from.getY();
            length = Math.hypot(dx, dy);
            ux = dx / length;
            uy = dy / length;
        }

        double bearing() { return CompassHeading.normalize(Math.toDegrees(Math.atan2(ux, -uy))); }
    }

    private final Map<Long, List<Segment>> exits = new HashMap<>();
    private NavigationNode node;
    private Segment segment;
    private double offset, x, y, score, targetX, targetY, dx, dy, distance;
    private Segment best;
    private double bestOffset;
    private String rejection;
    private boolean forwardCandidate, progressCandidate;

    FloorPdrMatcher(List<NavigationNode> nodes, List<NavigationEdge> edges) {
        Map<Long, NavigationNode> byId = new HashMap<>();
        for (NavigationNode item : nodes) byId.put(item.getId(), item);
        for (NavigationEdge edge : edges) {
            NavigationNode from = byId.get(edge.getSourceNodeId()), to = byId.get(edge.getTargetNodeId());
            if (from == null || to == null || Math.hypot(to.getX() - from.getX(), to.getY() - from.getY()) < 0.01) continue;
            add(from, to);
            if (edge.isBidirectional()) add(to, from);
        }
    }

    private void add(NavigationNode from, NavigationNode to) {
        exits.computeIfAbsent(from.getId(), key -> new ArrayList<>()).add(new Segment(from, to));
    }

    List<Segment> outgoing(NavigationNode from) { return exits.getOrDefault(from.getId(), List.of()); }

    void start(NavigationNode start) {
        node = start;
        segment = null;
        x = start.getX();
        y = start.getY();
    }

    // Bearings are clockwise from up. Map X increases right and map Y increases down.
    static double alignment(double magneticHeading, Segment reference) {
        return CompassHeading.normalize(reference.bearing() - magneticHeading);
    }

    static double mapBearing(double magneticHeading, double alignment) {
        return CompassHeading.normalize(magneticHeading + alignment);
    }

    boolean move(double east, double north, double alignment) {
        rejection = null;
        targetX = targetY = Double.NaN;
        forwardCandidate = progressCandidate = false;
        if (node == null && segment == null) {
            rejection = "no_anchor";
            return false;
        }
        distance = Math.hypot(east, north);
        if (!(distance > 0) || !Double.isFinite(distance)) {
            rejection = "invalid_increment";
            return false;
        }
        double bearing = Math.toRadians(mapBearing(Math.toDegrees(Math.atan2(east, north)), alignment));
        dx = distance * Math.sin(bearing);
        dy = -distance * Math.cos(bearing);

        targetX = x + dx;
        targetY = y + dy;
        score = distance;
        best = null;
        if (segment == null) {
            for (Segment exit : outgoing(node)) considerDirection(exit, 0);
        } else {
            considerDirection(segment, offset);
            for (Segment reverse : outgoing(segment.to)) {
                if (reverse.to.getId().equals(segment.from.getId())) {
                    considerDirection(reverse, reverse.length - offset);
                    break;
                }
            }
        }
        if (best == null) {
            rejection = !forwardCandidate ? "no_forward_edge"
                    : !progressCandidate ? "no_edge_progress" : "projection_not_closer";
            return false;
        }
        x = best.from.getX() + bestOffset * best.ux;
        y = best.from.getY() + bestOffset * best.uy;
        if (best.length - bestOffset < 1e-6) {
            node = best.to;
            segment = null;
        } else {
            node = null;
            segment = best;
            offset = bestOffset;
        }
        return true;
    }

    private void considerDirection(Segment edge, double at) {
        consider(edge, at, distance);
        double toJunction = edge.length - at;
        // A step can finish the incoming edge, then use only its remaining distance on a connected exit.
        if (toJunction < distance) {
            for (Segment exit : outgoing(edge.to)) {
                if (!exit.to.getId().equals(edge.from.getId())) consider(exit, 0, distance - toJunction);
            }
        }
    }

    private boolean forward(Segment edge) {
        return (dx * edge.ux + dy * edge.uy) / distance >= 0.45;
    }

    private void consider(Segment edge, double at, double budget) {
        if (!forward(edge)) return;
        forwardCandidate = true;
        double projection = (targetX - edge.from.getX()) * edge.ux + (targetY - edge.from.getY()) * edge.uy;
        double next = Math.min(edge.length, Math.min(at + budget, projection));
        if (next <= at + 1e-6) return;
        progressCandidate = true;
        double error = Math.hypot(targetX - edge.from.getX() - next * edge.ux,
                targetY - edge.from.getY() - next * edge.uy);
        if (error < score - 1e-6) {
            score = error;
            best = edge;
            bestOffset = next;
        }
    }

    double proposedX() { return targetX; }
    double proposedY() { return targetY; }
    String rejection() { return rejection; }

    double x() { return x; }
    double y() { return y; }
}
