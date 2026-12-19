package com.webox.preference.dao;

import com.webox.preference.model.PreferenceDO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface PreferenceMapper {

    @Select("SELECT user_id, allergens, preferred_cuisines, spice_preference, flavor_preference, budget_min, budget_max, recommend_enabled FROM user_preferences WHERE user_id = #{userId}")
    PreferenceDO findByUserId(Long userId);

    @Insert("INSERT INTO user_preferences (user_id, allergens, preferred_cuisines, spice_preference, flavor_preference, budget_min, budget_max, recommend_enabled) " +
            "VALUES (#{userId}, #{allergens}, #{preferredCuisines}, #{spicePreference}, #{flavorPreference}, #{budgetMin}, #{budgetMax}, #{recommendEnabled}) " +
            "ON DUPLICATE KEY UPDATE allergens = VALUES(allergens), preferred_cuisines = VALUES(preferred_cuisines), " +
            "spice_preference = VALUES(spice_preference), flavor_preference = VALUES(flavor_preference), " +
            "budget_min = VALUES(budget_min), budget_max = VALUES(budget_max), recommend_enabled = VALUES(recommend_enabled)")
    int upsert(PreferenceDO pref);

    @Update("UPDATE user_preferences SET recommend_enabled = #{enabled} WHERE user_id = #{userId}")
    int updateRecommendEnabled(@org.apache.ibatis.annotations.Param("userId") Long userId,
                               @org.apache.ibatis.annotations.Param("enabled") boolean enabled);
}
