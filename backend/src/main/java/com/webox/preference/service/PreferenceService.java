package com.webox.preference.service;

import com.webox.common.enums.Allergen;
import com.webox.common.enums.Category;
import com.webox.common.enums.FlavorPreference;
import com.webox.common.enums.SpiceLevel;
import com.webox.common.exception.BusinessException;
import com.webox.common.exception.ErrorCode;
import com.webox.common.util.MoneyUtils;
import com.webox.preference.model.PreferenceDO;
import com.webox.preference.model.PreferenceDTO;
import com.webox.preference.model.PreferenceRequest;
import com.webox.preference.repo.PreferenceRepo;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class PreferenceService {
    private final PreferenceRepo preferenceRepo;

    public PreferenceService(PreferenceRepo preferenceRepo) {
        this.preferenceRepo = preferenceRepo;
    }

    public PreferenceDTO get(Long userId) {
        return PreferenceDTO.fromDO(preferenceRepo.findByUserId(userId));
    }

    public PreferenceDO getDO(Long userId) {
        return preferenceRepo.findByUserId(userId);
    }

    public PreferenceDTO save(Long userId, PreferenceRequest request) {
        if (request == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Preferences are required");
        }
        Set<String> allergens = new LinkedHashSet<>();
        Set<String> cuisines = new LinkedHashSet<>();
        String spice;
        String flavor;
        try {
            if (request.allergens() != null) {
                for (String a : request.allergens()) {
                    allergens.add(Allergen.fromValue(a).getValue());
                }
            }
            if (request.preferredCuisines() != null) {
                for (String c : request.preferredCuisines()) {
                    cuisines.add(Category.fromValue(c).getValue());
                }
            }
            spice = request.spicePreference() == null || request.spicePreference().isBlank()
                    ? null : SpiceLevel.fromValue(request.spicePreference()).getValue();
            flavor = request.flavorPreference() == null || request.flavorPreference().isBlank()
                    ? null : FlavorPreference.fromValue(request.flavorPreference()).getValue();
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, e.getMessage());
        }

        BigDecimal budgetMin = request.budgetMin() == null ? null : MoneyUtils.scale(request.budgetMin());
        BigDecimal budgetMax = request.budgetMax() == null ? null : MoneyUtils.scale(request.budgetMax());
        if (budgetMin != null && budgetMin.signum() < 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Budget must not be negative");
        }
        if (budgetMax != null && budgetMax.signum() < 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Budget must not be negative");
        }
        if (budgetMin != null && budgetMax != null && budgetMin.compareTo(budgetMax) > 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Minimum budget cannot exceed maximum budget");
        }
        PreferenceDO pref = new PreferenceDO();
        pref.setUserId(userId);
        pref.setAllergens(String.join(",", allergens));
        pref.setPreferredCuisines(String.join(",", cuisines));
        pref.setSpicePreference(spice);
        pref.setFlavorPreference(flavor);
        pref.setBudgetMin(budgetMin);
        pref.setBudgetMax(budgetMax);
        pref.setRecommendEnabled(Boolean.TRUE.equals(request.recommendEnabled()));
        preferenceRepo.save(pref);
        return PreferenceDTO.fromDO(pref);
    }

    public Set<String> findMatchedAllergens(Long userId, Collection<String> dishAllergens) {
        if (userId == null || dishAllergens == null || dishAllergens.isEmpty()) {
            return Set.of();
        }
        PreferenceDTO pref = get(userId);
        if (pref.allergens().isEmpty()) {
            return Set.of();
        }
        Set<String> flagged = pref.allergens().stream().map(String::toLowerCase).collect(Collectors.toSet());
        return dishAllergens.stream()
                .filter(a -> flagged.contains(a.toLowerCase()))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public List<String> allergensOf(PreferenceDO pref) {
        if (pref == null) {
            return new ArrayList<>();
        }
        return PreferenceDTO.splitCsv(pref.getAllergens());
    }
}
