package com.Daemon.TaskAppEncryption.service;

import com.Daemon.TaskAppEncryption.entity.*;
import com.Daemon.TaskAppEncryption.enums.*;
import com.Daemon.TaskAppEncryption.repository.*;
import com.Daemon.TaskAppEncryption.dto.ApiModels.*;
import com.Daemon.TaskAppEncryption.security.CryptoFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import java.util.*;
import static com.Daemon.TaskAppEncryption.service.ApiAccess.*;
@Service @RequiredArgsConstructor
public class TaskService {
    private final TaskRepository tasks;
    private final TaskLockRepository locks;
    private final TaskAssignmentRepository assignments;
    private final AssignmentRecipientRepository recipients;
    private final GroupMemberRepository members;
    private final TaskKeyRepository keys;
    private final NotificationRepository notifications;
    private final GroupService groups;
    private final ApiAccess access;
    private final CryptoFormat crypto;
    private final AuditService audit;
    private Task task(UUID id) { return tasks.findById(id).orElseThrow(()->error(HttpStatus.NOT_FOUND,"Task not found")); }
    private Task locked(UUID id) { return locks.lockById(id).orElseThrow(()->error(HttpStatus.NOT_FOUND,"Task not found")); }
    private TaskKey ownKey(Task t,User u) { return keys.findById(new TaskKeyId(t.getId(),u.getId())).orElseThrow(()->error(HttpStatus.FORBIDDEN,"Not a task participant")); }
    private TaskView view(TaskKey k) { Task t=k.getTask(); return new TaskView(t.getId(),t.getCreator().getId(),t.getEncryptedPayload(),t.getIvNonce(),t.getAuthTag(),t.getSignature(),t.getStatus(),t.getCreatedAt(),k.getEncryptedTek()); }
    private record Destination(User user,Group group,List<User> users) {}
    /** Ierarhia rolurilor: un task se poate aloca/delega doar către același nivel sau mai jos. */
    private static int rank(Role r) { return switch(r) { case USER -> 0; case MANAGER -> 1; case ADMIN -> 2; }; }
    private void requireAllowedRecipients(User actor,Destination d) {
        for(User u:d.users()) {
            require(rank(u.getRole())<=rank(actor.getRole()),HttpStatus.FORBIDDEN,"Cannot assign tasks to a higher role: "+u.getUsername());
        }
    }
    private Destination resolve(Recipient r) {
        require((r.userId()==null)!=(r.groupId()==null),HttpStatus.BAD_REQUEST,"Specify exactly one recipient");
        if(r.userId()!=null) { User u=access.user(r.userId()); require(u.isActive(),HttpStatus.CONFLICT,"User is deactivated"); return new Destination(u,null,List.of(u)); }
        Group g=groups.group(r.groupId());
        List<User> users=members.findAllByGroup_Id(g.getId()).stream().map(GroupMember::getUser).filter(User::isActive).toList();
        require(!users.isEmpty(),HttpStatus.BAD_REQUEST,"Empty group"); return new Destination(null,g,users);
    }
    private Map<UUID,String> validateKeys(List<WrappedKey> input,Set<UUID> expected) {
        Map<UUID,String> map=new HashMap<>();
        for(WrappedKey k:input) { crypto.validateEnvelope(k.encryptedTek()); require(map.putIfAbsent(k.userId(),k.encryptedTek())==null,HttpStatus.BAD_REQUEST,"Duplicate key recipient"); }
        require(map.keySet().equals(expected),HttpStatus.BAD_REQUEST,"Provide one wrapped key for each required user, no extras"); return map;
    }
    private void saveKey(Task task,User u,Map<UUID,String> map) {
        keys.save(new TaskKey(new TaskKeyId(task.getId(),u.getId()),task,u,map.get(u.getId())));
    }
    private AssignmentView addAssignment(Task t,User actor,Destination d,TaskAssignment parent,int depth,Map<UUID,String> map) {
        TaskAssignment a=assignments.save(TaskAssignment.builder().task(t).parentAssignment(parent).fromUser(actor).toUser(d.user()).toGroup(d.group()).depth(depth).build());
        for(User u:d.users()) {
            recipients.save(AssignmentRecipient.builder().assignment(a).task(t).user(u).build()); saveKey(t,u,map);
        }
        return assignmentView(a,d.users().stream().map(User::getId).toList());
    }
    private AssignmentView assignmentView(TaskAssignment a,List<UUID> ids) {
        return new AssignmentView(a.getId(),a.getParentAssignment()==null?null:a.getParentAssignment().getId(),a.getFromUser().getId(),a.getToUser()==null?null:a.getToUser().getId(),a.getToGroup()==null?null:a.getToGroup().getId(),a.getDepth(),a.getAssignedAt(),ids);
    }
    @Transactional public TaskView create(String name,CreateTask r) {
        User actor=access.actor(name); require(!tasks.existsById(r.id()),HttpStatus.CONFLICT,"Task ID already exists");
        crypto.verifyTask(r.id(),actor.getId(),r.encryptedPayload(),r.ivNonce(),r.authTag(),r.signature(),actor.getPublicKeySign());
        Destination d=resolve(r.recipient());
        if(d.group()!=null) d=new Destination(null,d.group(),d.users().stream().filter(u->!u.getId().equals(actor.getId())).toList());
        require(!d.users().isEmpty(),HttpStatus.BAD_REQUEST,"No new recipients");
        requireAllowedRecipients(actor,d);
        Set<UUID> expected=new HashSet<>(); expected.add(actor.getId());
        for(User u:d.users()) require(expected.add(u.getId()),HttpStatus.BAD_REQUEST,"Creator cannot assign to self");
        Map<UUID,String> map=validateKeys(r.keys(),expected);
        Task t=tasks.save(Task.builder().id(r.id()).creator(actor).encryptedPayload(r.encryptedPayload()).ivNonce(r.ivNonce()).authTag(r.authTag()).signature(r.signature()).build());
        saveKey(t,actor,map); addAssignment(t,actor,d,null,1,map); audit.record(actor,AuditAction.CREATE_TASK,t.getId()); return view(ownKey(t,actor));
    }
    @Transactional public AssignmentView delegate(String name,UUID id,DelegateTask r) {
        User actor=access.actor(name); Task t=locked(id); ownKey(t,actor);
        require(t.getStatus()!=TaskStatus.CLOSED,HttpStatus.CONFLICT,"Task closed");
        TaskAssignment parent=assignments.findById(r.parentAssignmentId()).orElseThrow(()->error(HttpStatus.NOT_FOUND,"Parent not found"));
        require(parent.getTask().getId().equals(id),HttpStatus.BAD_REQUEST,"Parent belongs to another task");
        require(recipients.existsByAssignment_IdAndUser_Id(parent.getId(),actor.getId()),HttpStatus.FORBIDDEN,"Only recipient of parent may delegate");
        require(parent.getDepth()<3,HttpStatus.CONFLICT,"Maximum depth reached");
        Destination d=resolve(r.recipient()); requireAllowedRecipients(actor,d); Set<UUID> expected=new HashSet<>();
        for(User u:d.users()) {
            require(!keys.existsById(new TaskKeyId(id,u.getId())) && !recipients.existsByTask_IdAndUser_Id(id,u.getId()),HttpStatus.CONFLICT,"Recipient already has task"); expected.add(u.getId());
        }
        Map<UUID,String> map=validateKeys(r.keys(),expected); AssignmentView result=addAssignment(t,actor,d,parent,parent.getDepth()+1,map);
        audit.record(actor,AuditAction.DELEGATE_TASK,id); return result;
    }
    @Transactional(readOnly=true) public List<TaskView> list(String name,TaskStatus status) {
        User u=access.actor(name); return keys.findAllByUser_Id(u.getId()).stream().filter(k->status==null || k.getTask().getStatus()==status).map(this::view).toList();
    }
    @Transactional(readOnly=true) public TaskView get(String name,UUID id) { return view(ownKey(task(id),access.actor(name))); }
    @Transactional(readOnly=true) public List<AssignmentView> flow(String name,UUID id) {
        ownKey(task(id),access.actor(name)); return assignments.findAllByTask_Id(id).stream().sorted(Comparator.comparingInt(TaskAssignment::getDepth).thenComparing(TaskAssignment::getAssignedAt)).map(a->assignmentView(a,recipients.findAllByAssignment_Id(a.getId()).stream().map(r->r.getUser().getId()).toList())).toList();
    }
    @Transactional public TaskView status(String name,UUID id,TaskStatus next) {
        User actor=access.actor(name); Task t=locked(id); TaskKey key=ownKey(t,actor); TaskStatus old=t.getStatus();
        // Statusul îl schimbă doar cine a PRIMIT task-ul (destinatarii), nu creatorul/managerul care l-a alocat.
        require(recipients.existsByTask_IdAndUser_Id(id,actor.getId()),HttpStatus.FORBIDDEN,"Only assignees can change the task status");
        if(old==next) return view(key);
        require((old==TaskStatus.OPEN && next==TaskStatus.PENDING) || (old==TaskStatus.PENDING && next==TaskStatus.CLOSED),HttpStatus.CONFLICT,"Allowed transitions: OPEN -> PENDING -> CLOSED");
        t.setStatus(next);
        if(next==TaskStatus.CLOSED) {
            for(TaskKey k:keys.findAllByTask_Id(id)) notifications.save(Notification.builder().task(t).user(k.getUser()).build());
            audit.record(actor,AuditAction.CLOSE_TASK,id);
        } else audit.record(actor,AuditAction.UPDATE_TASK_STATUS,id);
        return view(key);
    }
}
