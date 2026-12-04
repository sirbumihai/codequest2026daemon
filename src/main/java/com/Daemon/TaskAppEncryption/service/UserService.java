package com.Daemon.TaskAppEncryption.service;

import com.Daemon.TaskAppEncryption.entity.User;
import com.Daemon.TaskAppEncryption.enums.Role;
import com.Daemon.TaskAppEncryption.repository.UserRepository;
import com.Daemon.TaskAppEncryption.dto.ApiModels.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import java.util.*;
import static com.Daemon.TaskAppEncryption.service.ApiAccess.*;
@Service @RequiredArgsConstructor
public class UserService {
    private final UserRepository users;
    private final ApiAccess access;
    public static PublicUser view(User u) { return new PublicUser(u.getId(),u.getUsername(),u.getRole(),u.getPublicKeyEnc(),u.getPublicKeySign()); }
    @Transactional(readOnly=true) public List<PublicUser> list() { return users.findAll().stream().map(UserService::view).toList(); }
    @Transactional(readOnly=true) public PublicUser get(UUID id) { return view(access.user(id)); }
    @Transactional public PublicUser changeRole(String actor,UUID id,Role role) {
        User admin=access.actor(actor); require(admin.getRole()==Role.ADMIN,HttpStatus.FORBIDDEN,"Admin required");
        require(!admin.getId().equals(id),HttpStatus.BAD_REQUEST,"Cannot change own role");
        User target=access.user(id); target.setRole(role); return view(target);
    }
}
