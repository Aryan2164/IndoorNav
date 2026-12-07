package com.indoornav.backend.repository;

import com.indoornav.backend.entity.NavigationNode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface NavigationNodeRepository extends JpaRepository<NavigationNode, Long> {
    List<NavigationNode> findByFloorId(Long floorId);
    Optional<NavigationNode> findByFloorIdAndNodeCode(Long floorId, String nodeCode);
    List<NavigationNode> findAllByAssociatedRoomId(Long roomId);
    long countByFloorId(Long floorId);
}
