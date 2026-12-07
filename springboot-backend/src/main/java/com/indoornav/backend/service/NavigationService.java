package com.indoornav.backend.service;

import com.indoornav.backend.dto.*;
import com.indoornav.backend.entity.Floor;
import com.indoornav.backend.entity.NavigationEdge;
import com.indoornav.backend.entity.NavigationNode;
import com.indoornav.backend.entity.Room;
import com.indoornav.backend.exception.ConflictException;
import com.indoornav.backend.exception.NavigationException;
import com.indoornav.backend.exception.ResourceNotFoundException;
import com.indoornav.backend.exception.ValidationException;
import com.indoornav.backend.repository.FloorRepository;
import com.indoornav.backend.repository.NavigationEdgeRepository;
import com.indoornav.backend.repository.NavigationNodeRepository;
import com.indoornav.backend.repository.RoomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class NavigationService {

    private final NavigationNodeRepository nodeRepository;
    private final NavigationEdgeRepository edgeRepository;
    private final RoomRepository roomRepository;
    private final FloorRepository floorRepository;

    public NavigationService(
            NavigationNodeRepository nodeRepository,
            NavigationEdgeRepository edgeRepository,
            RoomRepository roomRepository,
            FloorRepository floorRepository
    ) {
        this.nodeRepository = nodeRepository;
        this.edgeRepository = edgeRepository;
        this.roomRepository = roomRepository;
        this.floorRepository = floorRepository;
    }

    public NavigationGraphDto getNavigationGraph(Long floorId) {
        Floor floor = requireFloor(floorId);
        List<NavigationNode> nodes = nodesFor(floor);
        List<NavigationEdge> edges = edgesFor(floor, nodes);

        NavigationGraphDto graph = new NavigationGraphDto();
        graph.setFloorId(floorId);
        graph.setComponentCount(componentCount(nodes, edges));
        graph.setNodes(nodes.stream().map(n -> {
            NavigationGraphDto.NodeDto dto = new NavigationGraphDto.NodeDto();
            dto.setId(n.getId());
            dto.setNodeCode(n.getNodeCode());
            dto.setNodeType(n.getNodeType());
            dto.setX(n.getXCoordinate());
            dto.setY(n.getYCoordinate());
            dto.setLabel(n.getLabel());
            dto.setAssociatedRoomId(n.getAssociatedRoomId());
            return dto;
        }).collect(Collectors.toList()));

        graph.setEdges(edges.stream().map(e -> {
            NavigationGraphDto.EdgeDto dto = new NavigationGraphDto.EdgeDto();
            dto.setId(e.getId());
            dto.setSourceNodeId(e.getSourceNode().getId());
            dto.setTargetNodeId(e.getTargetNode().getId());
            dto.setDistanceMeters(e.getDistanceMeters());
            dto.setBidirectional(e.isBidirectional());
            dto.setAccessible(e.isAccessible());
            return dto;
        }).collect(Collectors.toList()));

        return graph;
    }

    public RouteResponse calculateRoute(RouteRequest request) {
        Long floorId = request.getFloorId();
        Floor floor = requireFloor(floorId);
        List<NavigationNode> allNodes = nodesFor(floor);
        List<NavigationEdge> allEdges = edgesFor(floor, allNodes);

        if (allNodes.isEmpty()) {
            throw new NavigationException("No navigation graph defined for floor ID: " + floorId);
        }

        NavigationNode startNode = null;
        if (request.getStartNodeId() != null) {
            startNode = nodeRepository.findById(request.getStartNodeId())
                    .orElseThrow(() -> new ResourceNotFoundException("Start node not found with id: " + request.getStartNodeId()));
        } else if (request.getStartX() != null && request.getStartY() != null) {
            startNode = findClosestNode(request.getStartX(), request.getStartY(), allNodes);
        } else {
            throw new NavigationException("Either startNodeId or start coordinates (startX, startY) must be provided.");
        }

        NavigationNode goalNode = null;
        String destinationName = "Destination";

        if (request.getDestinationRoomId() != null) {
            Room room = roomRepository.findById(request.getDestinationRoomId())
                    .orElseThrow(() -> new ResourceNotFoundException("Destination room not found with id: " + request.getDestinationRoomId()));
            destinationName = room.getRoomName();
            if (!room.getFloor().getId().equals(floorId) || room.isDemo() != floor.isDemo()) {
                throw new ValidationException("Destination room is outside the selected floor or mode.");
            }
            List<NavigationNode> entrances = allNodes.stream()
                    .filter(node -> room.getId().equals(node.getAssociatedRoomId())).toList();
            if (entrances.size() != 1) {
                throw new NavigationException("Configure exactly one navigation entrance for this room.");
            }
            goalNode = entrances.get(0);
        } else if (request.getDestinationNodeId() != null) {
            goalNode = nodeRepository.findById(request.getDestinationNodeId())
                    .orElseThrow(() -> new ResourceNotFoundException("Destination node not found with id: " + request.getDestinationNodeId()));
            destinationName = goalNode.getLabel();
        } else {
            throw new NavigationException("Either destinationRoomId or destinationNodeId must be provided.");
        }

        if (!startNode.getFloor().getId().equals(floorId) || !goalNode.getFloor().getId().equals(floorId)
                || startNode.isDemo() != floor.isDemo() || goalNode.isDemo() != floor.isDemo()) {
            throw new ValidationException("Route endpoints must belong to the selected floor and mode.");
        }

        // Filter edges if accessibleOnly is requested
        List<NavigationEdge> activeEdges = allEdges;
        if (request.isAccessibleOnly()) {
            activeEdges = allEdges.stream().filter(NavigationEdge::isAccessible).collect(Collectors.toList());
        }

        return AStarPathFinder.findPath(startNode, goalNode, allNodes, activeEdges, destinationName);
    }

    private NavigationNode findClosestNode(double x, double y, List<NavigationNode> nodes) {
        NavigationNode closest = null;
        double minDistance = Double.MAX_VALUE;

        for (NavigationNode n : nodes) {
            double dx = n.getXCoordinate() - x;
            double dy = n.getYCoordinate() - y;
            double d = Math.sqrt(dx * dx + dy * dy);
            if (d < minDistance) {
                minDistance = d;
                closest = n;
            }
        }

        if (closest == null || minDistance > 4.0) {
            throw new NavigationException("Could not find any walkable node near coordinates (" + x + ", " + y + ")");
        }
        return closest;
    }

    // ── Admin Graph CRUD ──────────────────────────────────────────────────────

    private Floor requireFloor(Long floorId) {
        return floorRepository.findById(floorId)
                .orElseThrow(() -> new ResourceNotFoundException("Floor not found: " + floorId));
    }

    private List<NavigationNode> nodesFor(Floor floor) {
        return nodeRepository.findByFloorId(floor.getId()).stream().filter(n -> n.isDemo() == floor.isDemo()).toList();
    }

    private List<NavigationEdge> edgesFor(Floor floor, List<NavigationNode> nodes) {
        Set<Long> ids = nodes.stream().map(NavigationNode::getId).collect(Collectors.toSet());
        return edgeRepository.findByFloorId(floor.getId()).stream().filter(edge ->
                edge.isDemo() == floor.isDemo() && ids.contains(edge.getSourceNode().getId())
                        && ids.contains(edge.getTargetNode().getId())).toList();
    }

    private int componentCount(List<NavigationNode> nodes, List<NavigationEdge> edges) {
        var neighbors = new HashMap<Long, List<Long>>();
        nodes.forEach(node -> neighbors.put(node.getId(), new ArrayList<>()));
        for (NavigationEdge edge : edges) {
            long from = edge.getSourceNode().getId(), to = edge.getTargetNode().getId();
            neighbors.get(from).add(to);
            neighbors.get(to).add(from);
        }
        Set<Long> visited = new HashSet<>();
        int count = 0;
        for (long node : neighbors.keySet()) {
            if (!visited.add(node)) continue;
            count++;
            var queue = new ArrayDeque<Long>();
            queue.add(node);
            while (!queue.isEmpty()) {
                for (long next : neighbors.get(queue.remove())) {
                    if (visited.add(next)) queue.add(next);
                }
            }
        }
        return count;
    }

    private void validateNode(NavigationNodeDto dto, Floor floor, Long nodeId) {
        if (!floor.getId().equals(dto.getFloorId()) || dto.isDemo() != floor.isDemo()
                || !Double.isFinite(dto.getX()) || !Double.isFinite(dto.getY())
                || dto.getX() < 0 || dto.getX() > floor.getWidthMeters()
                || dto.getY() < 0 || dto.getY() > floor.getHeightMeters()) {
            throw new ValidationException("Node floor, mode or coordinates are invalid.");
        }
        if (nodeRepository.findByFloorIdAndNodeCode(floor.getId(), dto.getNodeCode())
                .filter(node -> !Objects.equals(node.getId(), nodeId)).isPresent()) {
            throw new ConflictException("Node code already exists on this floor.");
        }
        if (dto.getAssociatedRoomId() == null) return;
        Room room = roomRepository.findById(dto.getAssociatedRoomId())
                .orElseThrow(() -> new ResourceNotFoundException("Associated room not found."));
        if (!room.getFloor().getId().equals(floor.getId()) || room.isDemo() != floor.isDemo()) {
            throw new ValidationException("Associated room belongs to a different floor or mode.");
        }
        if (nodeRepository.findAllByAssociatedRoomId(room.getId()).stream()
                .anyMatch(node -> !Objects.equals(node.getId(), nodeId))) {
            throw new ConflictException("This room already has a navigation entrance.");
        }
    }

    @Transactional
    public NavigationNodeDto createNode(NavigationNodeDto dto) {
        Floor floor = requireFloor(dto.getFloorId());
        validateNode(dto, floor, null);
        NavigationNode node = new NavigationNode();
        node.setFloor(floor);
        node.setNodeCode(dto.getNodeCode());
        node.setNodeType(dto.getNodeType() != null ? dto.getNodeType() : "CORRIDOR");
        node.setXCoordinate(dto.getX());
        node.setYCoordinate(dto.getY());
        node.setLabel(dto.getLabel());
        node.setAssociatedRoomId(dto.getAssociatedRoomId());
        node.setDemo(floor.isDemo());
        return toNodeDto(nodeRepository.save(node));
    }

    @Transactional
    public NavigationNodeDto updateNode(Long id, NavigationNodeDto dto) {
        NavigationNode node = nodeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Navigation node not found: " + id));
        validateNode(dto, node.getFloor(), id);
        node.setNodeCode(dto.getNodeCode());
        if (dto.getNodeType() != null) node.setNodeType(dto.getNodeType());
        node.setXCoordinate(dto.getX());
        node.setYCoordinate(dto.getY());
        node.setLabel(dto.getLabel());
        node.setAssociatedRoomId(dto.getAssociatedRoomId());
        return toNodeDto(nodeRepository.save(node));
    }

    @Transactional
    public void deleteNode(Long id) {
        if (!nodeRepository.existsById(id)) {
            throw new ResourceNotFoundException("Navigation node not found: " + id);
        }
        edgeRepository.deleteBySourceNodeIdOrTargetNodeId(id, id);
        nodeRepository.deleteById(id);
    }

    @Transactional
    public NavigationEdgeDto createEdge(NavigationEdgeDto dto) {
        NavigationNode src = requireNode(dto.getSourceNodeId());
        NavigationNode tgt = requireNode(dto.getTargetNodeId());
        validateEdge(dto, src, tgt, src.getFloor());
        NavigationEdge edge = new NavigationEdge(src, tgt, dto.getDistanceMeters(), dto.isBidirectional(), dto.isAccessible());
        edge.setDemo(src.isDemo());
        return toEdgeDto(edgeRepository.save(edge));
    }

    @Transactional
    public NavigationEdgeDto updateEdge(Long id, NavigationEdgeDto dto) {
        NavigationEdge edge = edgeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Navigation edge not found: " + id));
        NavigationNode source = requireNode(dto.getSourceNodeId());
        NavigationNode target = requireNode(dto.getTargetNodeId());
        validateEdge(dto, source, target, edge.getSourceNode().getFloor());
        edge.setSourceNode(source);
        edge.setTargetNode(target);
        edge.setDistanceMeters(dto.getDistanceMeters());
        edge.setBidirectional(dto.isBidirectional());
        edge.setAccessible(dto.isAccessible());
        return toEdgeDto(edgeRepository.save(edge));
    }

    @Transactional
    public void deleteEdge(Long id) {
        if (!edgeRepository.existsById(id)) {
            throw new ResourceNotFoundException("Navigation edge not found: " + id);
        }
        edgeRepository.deleteById(id);
    }

    private NavigationNode requireNode(Long id) {
        return nodeRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Node not found: " + id));
    }

    private void validateEdge(NavigationEdgeDto dto, NavigationNode source, NavigationNode target, Floor floor) {
        if (source.getId().equals(target.getId()) || !source.getFloor().getId().equals(floor.getId())
                || !target.getFloor().getId().equals(floor.getId()) || source.isDemo() != floor.isDemo()
                || target.isDemo() != floor.isDemo() || dto.isDemo() != floor.isDemo()
                || !Double.isFinite(dto.getDistanceMeters()) || dto.getDistanceMeters() <= 0) {
            throw new ValidationException("Edge endpoints, distance or mode are invalid.");
        }
    }

    private NavigationNodeDto toNodeDto(NavigationNode n) {
        NavigationNodeDto dto = new NavigationNodeDto();
        dto.setId(n.getId());
        dto.setFloorId(n.getFloor().getId());
        dto.setNodeCode(n.getNodeCode());
        dto.setNodeType(n.getNodeType());
        dto.setX(n.getXCoordinate());
        dto.setY(n.getYCoordinate());
        dto.setLabel(n.getLabel());
        dto.setAssociatedRoomId(n.getAssociatedRoomId());
        dto.setDemo(n.isDemo());
        return dto;
    }

    private NavigationEdgeDto toEdgeDto(NavigationEdge e) {
        NavigationEdgeDto dto = new NavigationEdgeDto();
        dto.setId(e.getId());
        dto.setSourceNodeId(e.getSourceNode().getId());
        dto.setTargetNodeId(e.getTargetNode().getId());
        dto.setDistanceMeters(e.getDistanceMeters());
        dto.setBidirectional(e.isBidirectional());
        dto.setAccessible(e.isAccessible());
        dto.setDemo(e.isDemo());
        return dto;
    }
}
