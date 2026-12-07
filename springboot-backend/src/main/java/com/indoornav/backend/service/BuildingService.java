package com.indoornav.backend.service;

import com.indoornav.backend.dto.*;
import com.indoornav.backend.entity.*;
import com.indoornav.backend.exception.ConflictException;
import com.indoornav.backend.exception.ResourceNotFoundException;
import com.indoornav.backend.exception.ValidationException;
import com.indoornav.backend.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional
public class BuildingService {

    private final BuildingRepository buildingRepository;
    private final FloorRepository floorRepository;
    private final RoomRepository roomRepository;
    private final ReferencePointRepository referencePointRepository;
    private final FingerprintReadingRepository readingRepository;
    private final NavigationNodeRepository navigationNodeRepository;

    public BuildingService(
            BuildingRepository buildingRepository,
            FloorRepository floorRepository,
            RoomRepository roomRepository,
            ReferencePointRepository referencePointRepository,
            FingerprintReadingRepository readingRepository,
            NavigationNodeRepository navigationNodeRepository
    ) {
        this.buildingRepository = buildingRepository;
        this.floorRepository = floorRepository;
        this.roomRepository = roomRepository;
        this.referencePointRepository = referencePointRepository;
        this.readingRepository = readingRepository;
        this.navigationNodeRepository = navigationNodeRepository;
    }

    public List<BuildingDto> getAllBuildings() {
        return getAllBuildings(null);
    }

    public List<BuildingDto> getAllBuildings(Boolean isDemo) {
        List<Building> list = (isDemo != null)
                ? buildingRepository.findByDemo(isDemo)
                : buildingRepository.findAll();
        return list.stream().map(this::toBuildingDto).collect(Collectors.toList());
    }

    public BuildingDto getBuildingById(Long id) {
        Building b = buildingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Building not found with id: " + id));
        return toBuildingDto(b);
    }

    public BuildingDto createBuilding(BuildingDto dto) {
        Building b = new Building(dto.getName(), dto.getDescription(), dto.getAddress(), dto.getTotalFloors());
        b.setDemo(dto.isDemo());
        b = buildingRepository.save(b);
        return toBuildingDto(b);
    }

    public BuildingDto updateBuilding(Long id, BuildingDto dto) {
        Building b = buildingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Building not found with id: " + id));
        b.setName(dto.getName());
        b.setDescription(dto.getDescription());
        b.setAddress(dto.getAddress());
        b.setTotalFloors(dto.getTotalFloors());
        b = buildingRepository.save(b);
        return toBuildingDto(b);
    }

    public void deleteBuilding(Long id) {
        if (!buildingRepository.existsById(id)) {
            throw new ResourceNotFoundException("Building not found with id: " + id);
        }
        if (!floorRepository.findByBuildingIdOrderByFloorNumberAsc(id).isEmpty()) {
            throw new ConflictException("Remove empty floors before deleting the building.");
        }
        buildingRepository.deleteById(id);
    }

    public List<FloorDto> getFloorsByBuilding(Long buildingId) {
        return getFloorsByBuilding(buildingId, null);
    }

    public List<FloorDto> getFloorsByBuilding(Long buildingId, Boolean isDemo) {
        List<Floor> floors = (isDemo != null)
                ? floorRepository.findByBuildingIdAndDemoOrderByFloorNumberAsc(buildingId, isDemo)
                : floorRepository.findByBuildingIdOrderByFloorNumberAsc(buildingId);
        return floors.stream().map(this::toFloorDto).collect(Collectors.toList());
    }

    public FloorDto getFloorById(Long floorId) {
        Floor f = floorRepository.findById(floorId)
                .orElseThrow(() -> new ResourceNotFoundException("Floor not found with id: " + floorId));
        return toFloorDto(f);
    }

    public FloorDto createFloor(FloorDto dto) {
        Building b = buildingRepository.findById(dto.getBuildingId())
                .orElseThrow(() -> new ResourceNotFoundException("Building not found with id: " + dto.getBuildingId()));
        if (floorRepository.findByBuildingIdAndFloorNumber(b.getId(), dto.getFloorNumber()).isPresent()) {
            throw new ConflictException("Floor number " + dto.getFloorNumber() + " already exists in building " + b.getId());
        }
        Floor f = new Floor(b, dto.getFloorNumber(), dto.getFloorName(), dto.getWidthMeters(), dto.getHeightMeters());
        f.setMapImageUrl(dto.getMapImageUrl());
        f.setGridScalePixelsPerMeter(dto.getGridScalePixelsPerMeter() > 0 ? dto.getGridScalePixelsPerMeter() : 20.0);
        f.setDemo(b.isDemo());
        f = floorRepository.save(f);
        return toFloorDto(f);
    }

    public FloorDto updateFloor(Long id, FloorDto dto) {
        Floor f = floorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Floor not found with id: " + id));
        double width = dto.getWidthMeters(), height = dto.getHeightMeters();
        if (!f.getBuilding().getId().equals(dto.getBuildingId()) || !Double.isFinite(width) || !Double.isFinite(height)
                || width <= 0 || height <= 0) {
            throw new ValidationException("Floor building or dimensions are invalid.");
        }
        if (floorRepository.findByBuildingIdAndFloorNumber(dto.getBuildingId(), dto.getFloorNumber())
                .filter(existing -> !existing.getId().equals(id)).isPresent()) {
            throw new ConflictException("Floor number already exists in this building.");
        }
        if (width < f.getWidthMeters() || height < f.getHeightMeters()) {
            boolean outOfBounds = roomRepository.findByFloorId(id).stream().anyMatch(r ->
                    r.getCenterX() > width || r.getCenterY() > height || r.getDoorX() > width || r.getDoorY() > height)
                    || referencePointRepository.findByFloorId(id).stream()
                        .anyMatch(point -> point.getXCoordinate() > width || point.getYCoordinate() > height)
                    || navigationNodeRepository.findByFloorId(id).stream()
                        .anyMatch(node -> node.getXCoordinate() > width || node.getYCoordinate() > height);
            if (outOfBounds) throw new ConflictException("The dimensions would leave configured points outside the floor.");
        }
        f.setFloorNumber(dto.getFloorNumber());
        f.setFloorName(dto.getFloorName());
        f.setWidthMeters(dto.getWidthMeters());
        f.setHeightMeters(dto.getHeightMeters());
        f.setMapImageUrl(dto.getMapImageUrl());
        if (dto.getGridScalePixelsPerMeter() > 0) {
            f.setGridScalePixelsPerMeter(dto.getGridScalePixelsPerMeter());
        }
        return toFloorDto(floorRepository.save(f));
    }

    public void deleteFloor(Long id) {
        if (!floorRepository.existsById(id)) {
            throw new ResourceNotFoundException("Floor not found with id: " + id);
        }
        long roomCount = roomRepository.countByFloorId(id);
        long refCount = referencePointRepository.countByFloorId(id);
        if (roomCount > 0 || refCount > 0 || navigationNodeRepository.countByFloorId(id) > 0) {
            throw new ConflictException("Cannot delete floor " + id + ": it still has " + roomCount
                    + " rooms, " + refCount + " reference points or navigation nodes. Delete them first.");
        }
        floorRepository.deleteById(id);
    }

    public List<RoomDto> getRoomsByFloor(Long floorId) {
        return getRoomsByFloor(floorId, null);
    }

    public List<RoomDto> getRoomsByFloor(Long floorId, Boolean isDemo) {
        List<Room> rooms = (isDemo != null)
                ? roomRepository.findByFloorIdAndDemo(floorId, isDemo)
                : roomRepository.findByFloorId(floorId);
        return rooms.stream().map(this::toRoomDto).collect(Collectors.toList());
    }

    public RoomDto getRoomById(Long id) {
        Room r = roomRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found with id: " + id));
        return toRoomDto(r);
    }

    public List<RoomDto> searchRooms(String query) {
        return searchRooms(query, null, null);
    }

    public List<RoomDto> searchRooms(String query, Long floorId, Long buildingId) {
        List<Room> rooms;
        if (floorId != null) {
            rooms = roomRepository.searchRoomsByFloor(floorId, query);
        } else if (buildingId != null) {
            rooms = roomRepository.searchRoomsByBuilding(buildingId, query);
        } else {
            rooms = roomRepository.searchRooms(query);
        }
        return rooms.stream().map(this::toRoomDto).collect(Collectors.toList());
    }

    public RoomDto createRoom(RoomDto dto) {
        Floor f = floorRepository.findById(dto.getFloorId())
                .orElseThrow(() -> new ResourceNotFoundException("Floor not found with id: " + dto.getFloorId()));
        validateCoordinatesWithinFloor(f, dto.getCenterX(), dto.getCenterY(), "Room center");
        validateCoordinatesWithinFloor(f, dto.getDoorX(), dto.getDoorY(), "Room door");
        Room r = new Room();
        r.setFloor(f);
        r.setRoomNumber(dto.getRoomNumber());
        r.setRoomName(dto.getRoomName());
        r.setRoomType(dto.getRoomType() != null ? dto.getRoomType() : "OFFICE");
        r.setCenterX(dto.getCenterX());
        r.setCenterY(dto.getCenterY());
        r.setWidthMeters(dto.getWidthMeters());
        r.setHeightMeters(dto.getHeightMeters());
        r.setDoorX(dto.getDoorX());
        r.setDoorY(dto.getDoorY());
        r.setDescription(dto.getDescription());
        r.setDemo(f.isDemo());
        r = roomRepository.save(r);
        return toRoomDto(r);
    }

    public RoomDto updateRoom(Long id, RoomDto dto) {
        Room r = roomRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found with id: " + id));
        Floor f = r.getFloor();
        validateCoordinatesWithinFloor(f, dto.getCenterX(), dto.getCenterY(), "Room center");
        validateCoordinatesWithinFloor(f, dto.getDoorX(), dto.getDoorY(), "Room door");
        r.setRoomNumber(dto.getRoomNumber());
        r.setRoomName(dto.getRoomName());
        if (dto.getRoomType() != null) r.setRoomType(dto.getRoomType());
        r.setCenterX(dto.getCenterX());
        r.setCenterY(dto.getCenterY());
        r.setWidthMeters(dto.getWidthMeters());
        r.setHeightMeters(dto.getHeightMeters());
        r.setDoorX(dto.getDoorX());
        r.setDoorY(dto.getDoorY());
        r.setDescription(dto.getDescription());
        return toRoomDto(roomRepository.save(r));
    }

    public void deleteRoom(Long id) {
        if (!roomRepository.existsById(id)) {
            throw new ResourceNotFoundException("Room not found with id: " + id);
        }
        roomRepository.deleteById(id);
    }

    public List<ReferencePointDto> getReferencePoints(Long floorId) {
        return getReferencePoints(floorId, null, false);
    }

    public List<ReferencePointDto> getReferencePoints(Long floorId, Boolean isDemo, boolean includeInactive) {
        List<ReferencePoint> list;
        if (isDemo != null) {
            list = includeInactive
                    ? referencePointRepository.findByFloorIdAndDemo(floorId, isDemo)
                    : referencePointRepository.findByFloorIdAndDemoAndActiveTrue(floorId, isDemo);
        } else {
            list = includeInactive
                    ? referencePointRepository.findByFloorId(floorId)
                    : referencePointRepository.findByFloorIdAndActiveTrue(floorId);
        }
        return list.stream().map(this::toRefPointDto).collect(Collectors.toList());
    }

    public ReferencePointDto getReferencePointById(Long id) {
        ReferencePoint p = referencePointRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Reference point not found with id: " + id));
        return toRefPointDto(p);
    }

    public ReferencePointDto createReferencePoint(ReferencePointDto dto) {
        Floor f = floorRepository.findById(dto.getFloorId())
                .orElseThrow(() -> new ResourceNotFoundException("Floor not found with id: " + dto.getFloorId()));
        validateCoordinatesWithinFloor(f, dto.getXCoordinate(), dto.getYCoordinate(), "Reference point");
        if (referencePointRepository.findByFloorIdAndPointCode(f.getId(), dto.getPointCode()).isPresent()) {
            throw new ConflictException("Point code '" + dto.getPointCode() + "' already exists on floor " + f.getId());
        }
        ReferencePoint p = new ReferencePoint();
        p.setFloor(f);
        p.setPointCode(dto.getPointCode());
        p.setXCoordinate(dto.getXCoordinate());
        p.setYCoordinate(dto.getYCoordinate());
        p.setDescription(dto.getDescription());
        p.setActive(dto.isActive());
        p.setDemo(f.isDemo());
        return toRefPointDto(referencePointRepository.save(p));
    }

    public ReferencePointDto updateReferencePoint(Long id, ReferencePointDto dto) {
        ReferencePoint p = referencePointRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Reference point not found with id: " + id));
        Floor f = p.getFloor();
        if (!f.getId().equals(dto.getFloorId())) {
            throw new ValidationException("Reference points cannot be moved between floors.");
        }
        validateCoordinatesWithinFloor(f, dto.getXCoordinate(), dto.getYCoordinate(), "Reference point");
        if ((p.getXCoordinate() != dto.getXCoordinate() || p.getYCoordinate() != dto.getYCoordinate())
                && readingRepository.countByReferencePointId(id) > 0) {
            throw new ConflictException("A surveyed point cannot be moved. Deactivate it and create a new point.");
        }
        referencePointRepository.findByFloorIdAndPointCode(f.getId(), dto.getPointCode())
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> { throw new ConflictException("Point code already exists in this floor."); });
        p.setPointCode(dto.getPointCode());
        p.setXCoordinate(dto.getXCoordinate());
        p.setYCoordinate(dto.getYCoordinate());
        p.setDescription(dto.getDescription());
        p.setActive(dto.isActive());
        return toRefPointDto(referencePointRepository.save(p));
    }

    public ReferencePointDto toggleReferencePointActive(Long id) {
        ReferencePoint p = referencePointRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Reference point not found with id: " + id));
        p.setActive(!p.isActive());
        return toRefPointDto(referencePointRepository.save(p));
    }

    public void deleteReferencePoint(Long id) {
        if (!referencePointRepository.existsById(id)) {
            throw new ResourceNotFoundException("Reference point not found with id: " + id);
        }
        long readingCount = readingRepository.countByReferencePointId(id);
        if (readingCount > 0) {
            throw new ConflictException("Cannot delete reference point " + id + ": it has " + readingCount
                    + " fingerprint readings. Deactivate it instead.");
        }
        referencePointRepository.deleteById(id);
    }

    private void validateCoordinatesWithinFloor(Floor floor, double x, double y, String label) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || x < 0 || x > floor.getWidthMeters() || y < 0 || y > floor.getHeightMeters()) {
            throw new ValidationException(label + " coordinates (" + x + ", " + y
                    + ") exceed floor bounds (0.." + floor.getWidthMeters() + ", 0.." + floor.getHeightMeters() + ")");
        }
    }

    private BuildingDto toBuildingDto(Building b) {
        BuildingDto dto = new BuildingDto();
        dto.setId(b.getId());
        dto.setName(b.getName());
        dto.setDescription(b.getDescription());
        dto.setAddress(b.getAddress());
        dto.setTotalFloors(b.getTotalFloors());
        dto.setDemo(b.isDemo());
        if (b.getFloors() != null) {
            dto.setFloors(b.getFloors().stream().map(this::toFloorDto).collect(Collectors.toList()));
        }
        return dto;
    }

    private FloorDto toFloorDto(Floor f) {
        FloorDto dto = new FloorDto();
        dto.setId(f.getId());
        dto.setBuildingId(f.getBuilding() != null ? f.getBuilding().getId() : null);
        dto.setFloorNumber(f.getFloorNumber());
        dto.setFloorName(f.getFloorName());
        dto.setWidthMeters(f.getWidthMeters());
        dto.setHeightMeters(f.getHeightMeters());
        dto.setMapImageUrl(f.getMapImageUrl());
        dto.setGridScalePixelsPerMeter(f.getGridScalePixelsPerMeter());
        dto.setDemo(f.isDemo());
        return dto;
    }

    private RoomDto toRoomDto(Room r) {
        RoomDto dto = new RoomDto();
        dto.setId(r.getId());
        dto.setFloorId(r.getFloor() != null ? r.getFloor().getId() : null);
        dto.setRoomNumber(r.getRoomNumber());
        dto.setRoomName(r.getRoomName());
        dto.setRoomType(r.getRoomType());
        dto.setCenterX(r.getCenterX());
        dto.setCenterY(r.getCenterY());
        dto.setWidthMeters(r.getWidthMeters());
        dto.setHeightMeters(r.getHeightMeters());
        dto.setDoorX(r.getDoorX());
        dto.setDoorY(r.getDoorY());
        dto.setDescription(r.getDescription());
        dto.setDemo(r.isDemo());
        return dto;
    }

    private ReferencePointDto toRefPointDto(ReferencePoint p) {
        ReferencePointDto dto = new ReferencePointDto();
        dto.setId(p.getId());
        dto.setFloorId(p.getFloor() != null ? p.getFloor().getId() : null);
        dto.setPointCode(p.getPointCode());
        dto.setXCoordinate(p.getXCoordinate());
        dto.setYCoordinate(p.getYCoordinate());
        dto.setDescription(p.getDescription());
        dto.setActive(p.isActive());
        dto.setDemo(p.isDemo());
        return dto;
    }
}
