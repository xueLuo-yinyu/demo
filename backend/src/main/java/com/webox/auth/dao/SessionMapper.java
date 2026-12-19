package com.webox.auth.dao;

import com.webox.auth.model.UserSessionDO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Select;

public interface SessionMapper {

    @Insert("INSERT INTO user_sessions (token, user_id, expires_at, created_at) VALUES (#{token}, #{userId}, #{expiresAt}, #{createdAt})")
    int insert(UserSessionDO session);

    @Select("SELECT token, user_id, expires_at, created_at FROM user_sessions WHERE token = #{token}")
    UserSessionDO findByToken(String token);

    @Delete("DELETE FROM user_sessions WHERE token = #{token}")
    int deleteByToken(String token);
}
