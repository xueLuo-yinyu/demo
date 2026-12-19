package com.webox.order.dao;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

public interface AddressMapper {

    @Select("SELECT address FROM user_addresses WHERE user_id = #{userId} ORDER BY created_at DESC, id DESC")
    List<String> listByUserId(Long userId);

    @Select("SELECT COUNT(id) FROM user_addresses WHERE user_id = #{userId} AND address = #{address}")
    int countByUserIdAndAddress(@Param("userId") Long userId, @Param("address") String address);

    @Insert("INSERT INTO user_addresses (user_id, address, created_at) VALUES (#{userId}, #{address}, #{createdAt})")
    int insert(@Param("userId") Long userId, @Param("address") String address, @Param("createdAt") LocalDateTime createdAt);
}
