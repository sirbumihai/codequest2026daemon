package com.Daemon.TaskAppEncryption.repository;

import com.Daemon.TaskAppEncryption.entity.GroupMember;
import com.Daemon.TaskAppEncryption.entity.GroupMemberId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface GroupMemberRepository
        extends JpaRepository<GroupMember, GroupMemberId> {

    List<GroupMember> findAllByGroup_Id(UUID groupId);

    List<GroupMember> findAllByUser_Id(UUID userId);

    boolean existsByGroup_IdAndUser_Id(UUID groupId, UUID userId);
}