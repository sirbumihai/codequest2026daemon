package com.Daemon.TaskAppEncryption.controller;

import com.Daemon.TaskAppEncryption.service.GroupService;
import com.Daemon.TaskAppEncryption.dto.ApiModels.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import java.util.*;

@RestController @RequestMapping("/api/groups") @RequiredArgsConstructor
public class GroupController {
    private final GroupService groups;
    @PostMapping @ResponseStatus(HttpStatus.CREATED) public GroupView create(Authentication a,@Valid @RequestBody GroupRequest r) { return groups.create(a.getName(),r); }
    @GetMapping public List<GroupView> list() { return groups.list(); }
    @GetMapping("/{id}") public GroupView get(@PathVariable UUID id) { return groups.get(id); }
    @PostMapping("/{id}/members") public GroupView add(Authentication a,@PathVariable UUID id,@Valid @RequestBody MemberRequest r) { return groups.add(a.getName(),id,r.userId()); }
    @DeleteMapping("/{id}/members/{userId}") public GroupView remove(Authentication a,@PathVariable UUID id,@PathVariable UUID userId) { return groups.remove(a.getName(),id,userId); }
}
