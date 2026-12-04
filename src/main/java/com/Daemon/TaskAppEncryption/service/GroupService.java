package com.Daemon.TaskAppEncryption.service;

import com.Daemon.TaskAppEncryption.entity.*;
import com.Daemon.TaskAppEncryption.enums.*;
import com.Daemon.TaskAppEncryption.repository.*;
import com.Daemon.TaskAppEncryption.dto.ApiModels.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import java.util.*;
import static com.Daemon.TaskAppEncryption.service.ApiAccess.*;
@Service @RequiredArgsConstructor
public class GroupService {
    private final GroupRepository groups;
    private final GroupMemberRepository members;
    private final ApiAccess access;
    private final AuditService audit;
    @Transactional public GroupView create(String name,GroupRequest request) {
        User actor=access.actor(name);
        require(actor.getRole()!=Role.USER,HttpStatus.FORBIDDEN,"Manager or admin required");
        User manager=request.managerId()==null?actor:access.user(request.managerId());
        require(actor.getRole()==Role.ADMIN || actor.getId().equals(manager.getId()),HttpStatus.FORBIDDEN,"Cannot assign another manager");
        require(manager.getRole()!=Role.USER,HttpStatus.BAD_REQUEST,"Invalid manager role");
        Group group=groups.save(Group.builder().name(request.name()).manager(manager).build());
        members.save(new GroupMember(new GroupMemberId(group.getId(),manager.getId()),group,manager));
        audit.record(actor,AuditAction.CREATE_GROUP,group.getId()); return view(group);
    }
    public Group group(UUID id) { return groups.findById(id).orElseThrow(()->error(HttpStatus.NOT_FOUND,"Group not found")); }
    private void manage(User actor,Group g) { require(actor.getRole()==Role.ADMIN || (actor.getRole()==Role.MANAGER && actor.getId().equals(g.getManager().getId())),HttpStatus.FORBIDDEN,"Group manager required"); }
    @Transactional public GroupView add(String name,UUID id,UUID userId) {
        User actor=access.actor(name); Group g=group(id); manage(actor,g); User u=access.user(userId);
        require(u.isActive(),HttpStatus.CONFLICT,"User is deactivated");
        require(!members.existsById(new GroupMemberId(id,userId)),HttpStatus.CONFLICT,"Already a member");
        members.save(new GroupMember(new GroupMemberId(id,userId),g,u)); audit.record(actor,AuditAction.ADD_GROUP_MEMBER,id); return view(g);
    }
    @Transactional public GroupView remove(String name,UUID id,UUID userId) {
        User actor=access.actor(name); Group g=group(id); manage(actor,g);
        require(!g.getManager().getId().equals(userId),HttpStatus.BAD_REQUEST,"Cannot remove manager");
        var key=new GroupMemberId(id,userId); require(members.existsById(key),HttpStatus.NOT_FOUND,"Not a member");
        members.deleteById(key); audit.record(actor,AuditAction.REMOVE_GROUP_MEMBER,id); return view(g);
    }
    @Transactional(readOnly=true) public List<GroupView> list() { return groups.findAll().stream().map(this::view).toList(); }
    @Transactional(readOnly=true) public GroupView get(UUID id) { return view(group(id)); }
    private GroupView view(Group g) { return new GroupView(g.getId(),g.getName(),g.getManager().getId(),members.findAllByGroup_Id(g.getId()).stream().map(m->UserService.view(m.getUser())).toList()); }
}
