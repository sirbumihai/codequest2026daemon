package com.Daemon.TaskAppEncryption.enums;

public enum AuditAction {
    REGISTER,
    LOGIN,
    LOGIN_FAILED,
    CREATE_GROUP,
    ADD_GROUP_MEMBER,
    REMOVE_GROUP_MEMBER,
    CREATE_TASK,
    DELEGATE_TASK,
    UPDATE_TASK_STATUS,
    CLOSE_TASK,
    ACCESS_DENIED,
    CHANGE_ROLE,
    DEACTIVATE_USER
}