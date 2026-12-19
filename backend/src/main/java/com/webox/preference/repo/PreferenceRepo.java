package com.webox.preference.repo;

import com.webox.preference.dao.PreferenceMapper;
import com.webox.preference.model.PreferenceDO;
import org.springframework.stereotype.Repository;

@Repository
public class PreferenceRepo {
    private final PreferenceMapper preferenceMapper;

    public PreferenceRepo(PreferenceMapper preferenceMapper) {
        this.preferenceMapper = preferenceMapper;
    }

    public PreferenceDO findByUserId(Long userId) {
        return preferenceMapper.findByUserId(userId);
    }

    public void save(PreferenceDO pref) {
        preferenceMapper.upsert(pref);
    }
}
