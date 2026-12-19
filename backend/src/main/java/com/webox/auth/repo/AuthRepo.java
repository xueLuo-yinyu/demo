package com.webox.auth.repo;

import com.webox.auth.dao.SessionMapper;
import com.webox.auth.dao.UserMapper;
import com.webox.auth.model.UserDO;
import com.webox.auth.model.UserSessionDO;
import org.springframework.stereotype.Repository;

@Repository
public class AuthRepo {
    private final UserMapper userMapper;
    private final SessionMapper sessionMapper;

    public AuthRepo(UserMapper userMapper, SessionMapper sessionMapper) {
        this.userMapper = userMapper;
        this.sessionMapper = sessionMapper;
    }

    public UserDO findUserByEmail(String email) {
        return userMapper.findByEmail(email);
    }

    public UserDO findUserById(Long id) {
        return userMapper.findById(id);
    }

    public void insertUser(UserDO user) {
        userMapper.insert(user);
    }

    public void insertSession(UserSessionDO session) {
        sessionMapper.insert(session);
    }

    public UserSessionDO findSession(String token) {
        return sessionMapper.findByToken(token);
    }

    public void deleteSession(String token) {
        sessionMapper.deleteByToken(token);
    }
}
