package com.indoornav.backend.repository;

import com.indoornav.backend.entity.NavigationEdge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NavigationEdgeRepository extends JpaRepository<NavigationEdge, Long> {
    @Query("SELECT e FROM NavigationEdge e WHERE e.sourceNode.floor.id = :floorId")
    List<NavigationEdge> findByFloorId(@Param("floorId") Long floorId);

    void deleteBySourceNodeIdOrTargetNodeId(Long sourceNodeId, Long targetNodeId);
}
