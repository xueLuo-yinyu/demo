package com.webox.auth.dao;

import com.webox.auth.model.UserDO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface UserMapper {

    @Select("SELECT id, email, password_hash, role, created_at FROM users WHERE email = #{email}")
    UserDO findByEmail(String email);

    @Select("SELECT id, email, password_hash, role, created_at FROM users WHERE id = #{id}")
    UserDO findById(Long id);

    @Insert("INSERT INTO users (email, password_hash, role, created_at) VALUES (#{email}, #{passwordHash}, #{role}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(UserDO user);

    @Select("SELECT id FROM users WHERE id = #{id} FOR UPDATE")
    Long lockById(Long id);

    @Update("UPDATE users SET password_hash = #{passwordHash} WHERE email = #{email}")
    int updatePassword(@org.apache.ibatis.annotations.Param("email") String email,
                       @org.apache.ibatis.annotations.Param("passwordHash") String passwordHash);
}
