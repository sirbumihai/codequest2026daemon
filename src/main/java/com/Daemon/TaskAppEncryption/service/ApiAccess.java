package com.Daemon.TaskAppEncryption.service;

import com.Daemon.TaskAppEncryption.entity.User;
import com.Daemon.TaskAppEncryption.repository.UserRepository;
import org.springframework.stereotype.Component;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import lombok.RequiredArgsConstructor;
import java.util.UUID;
@Component @RequiredArgsConstructor
public class ApiAccess {
    private final UserRepository users;
    public User actor(String name) { return users.findByUsername(name).orElseThrow(() -> error(HttpStatus.UNAUTHORIZED,"Unknown user")); }
    public User user(UUID id) { return users.findById(id).orElseThrow(() -> error(HttpStatus.NOT_FOUND,"User not found")); }
    public static ResponseStatusException error(HttpStatus status,String message) { return new ResponseStatusException(status,message); }
    public static void require(boolean condition,HttpStatus status,String message) { if(!condition) throw error(status,message); }
}
