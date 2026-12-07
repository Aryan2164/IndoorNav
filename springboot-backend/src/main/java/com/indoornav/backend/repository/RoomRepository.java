package com.indoornav.backend.repository;

import com.indoornav.backend.entity.Room;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RoomRepository extends JpaRepository<Room, Long> {
    List<Room> findByFloorId(Long floorId);
    List<Room> findByFloorIdAndDemo(Long floorId, boolean demo);
    long countByFloorId(Long floorId);

    @Query("SELECT r FROM Room r WHERE LOWER(r.roomName) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(r.roomNumber) LIKE LOWER(CONCAT('%', :query, '%'))")
    List<Room> searchRooms(@Param("query") String query);

    @Query("SELECT r FROM Room r WHERE r.floor.id = :floorId AND (LOWER(r.roomName) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(r.roomNumber) LIKE LOWER(CONCAT('%', :query, '%')))")
    List<Room> searchRoomsByFloor(@Param("floorId") Long floorId, @Param("query") String query);

    @Query("SELECT r FROM Room r WHERE r.floor.building.id = :buildingId AND (LOWER(r.roomName) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(r.roomNumber) LIKE LOWER(CONCAT('%', :query, '%')))")
    List<Room> searchRoomsByBuilding(@Param("buildingId") Long buildingId, @Param("query") String query);
}
