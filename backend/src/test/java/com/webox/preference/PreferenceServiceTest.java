package com.webox.preference;

import com.webox.common.exception.BusinessException;
import com.webox.preference.model.PreferenceDO;
import com.webox.preference.model.PreferenceDTO;
import com.webox.preference.model.PreferenceRequest;
import com.webox.preference.repo.PreferenceRepo;
import com.webox.preference.service.PreferenceService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PreferenceServiceTest {
    private final PreferenceRepo repo = mock(PreferenceRepo.class);
    private final PreferenceService service = new PreferenceService(repo);

    @Test
    void saveNormalizesAndPersistsPreferences() {
        PreferenceRequest request = new PreferenceRequest(
                List.of("Egg", "Dairy"),
                List.of("Chinese", "Light Meal"),
                "Medium", "Rich",
                new BigDecimal("15"), new BigDecimal("30"), true);
        PreferenceDTO dto = service.save(7L, request);
        assertEquals(List.of("Egg", "Dairy"), dto.allergens());
        assertEquals(List.of("Chinese", "Light Meal"), dto.preferredCuisines());
        assertEquals("15.00", dto.budgetMin());
        assertEquals("30.00", dto.budgetMax());
        assertTrue(dto.recommendEnabled());
        ArgumentCaptor<PreferenceDO> captor = ArgumentCaptor.forClass(PreferenceDO.class);
        verify(repo).save(captor.capture());
        assertEquals("Egg,Dairy", captor.getValue().getAllergens());
        assertEquals("Chinese,Light Meal", captor.getValue().getPreferredCuisines());
    }

    @Test
    void saveRejectsInvalidAllergen() {
        PreferenceRequest request = new PreferenceRequest(
                List.of("Seafood"), List.of(), null, null, null, null, false);
        assertThrows(BusinessException.class, () -> service.save(7L, request));
    }

    @Test
    void saveRejectsBudgetMinGreaterThanMax() {
        PreferenceRequest request = new PreferenceRequest(
                List.of(), List.of(), null, null, new BigDecimal("40"), new BigDecimal("20"), false);
        assertThrows(BusinessException.class, () -> service.save(7L, request));
    }

    @Test
    void findMatchedAllergensReturnsIntersection() {
        PreferenceDO pref = new PreferenceDO();
        pref.setAllergens("Egg,Dairy");
        when(repo.findByUserId(7L)).thenReturn(pref);
        Set<String> matched = service.findMatchedAllergens(7L, List.of("Egg", "Gluten"));
        assertEquals(Set.of("Egg"), matched);
    }

    @Test
    void getReturnsEmptyDefaultsWhenAbsent() {
        when(repo.findByUserId(7L)).thenReturn(null);
        PreferenceDTO dto = service.get(7L);
        assertTrue(dto.allergens().isEmpty());
        assertFalse(dto.recommendEnabled());
    }
}
