package com.Daemon.TaskAppEncryption.controller;

import com.Daemon.TaskAppEncryption.service.TaskService;
import com.Daemon.TaskAppEncryption.dto.ApiModels.*;
import com.Daemon.TaskAppEncryption.enums.TaskStatus;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import java.util.*;

@RestController @RequestMapping("/api/tasks") @RequiredArgsConstructor
public class TaskController {
    private final TaskService tasks;
    @PostMapping @ResponseStatus(HttpStatus.CREATED) public TaskView create(Authentication a,@Valid @RequestBody CreateTask r) { return tasks.create(a.getName(),r); }
    @GetMapping public List<TaskView> list(Authentication a,@RequestParam(required=false) TaskStatus status) { return tasks.list(a.getName(),status); }
    @GetMapping("/{id}") public TaskView get(Authentication a,@PathVariable UUID id) { return tasks.get(a.getName(),id); }
    @PostMapping("/{id}/delegate") @ResponseStatus(HttpStatus.CREATED) public AssignmentView delegate(Authentication a,@PathVariable UUID id,@Valid @RequestBody DelegateTask r) { return tasks.delegate(a.getName(),id,r); }
    @GetMapping("/{id}/flow") public List<AssignmentView> flow(Authentication a,@PathVariable UUID id) { return tasks.flow(a.getName(),id); }
    @PatchMapping("/{id}/status") public TaskView status(Authentication a,@PathVariable UUID id,@Valid @RequestBody StatusRequest r) { return tasks.status(a.getName(),id,r.status()); }
}
