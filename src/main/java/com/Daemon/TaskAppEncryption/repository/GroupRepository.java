package com.Daemon.TaskAppEncryption.repository;

import com.Daemon.TaskAppEncryption.entity.Group;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface GroupRepository extends JpaRepository<Group, UUID> {

    List<Group> findAllByManager_Id(UUID managerId);
}