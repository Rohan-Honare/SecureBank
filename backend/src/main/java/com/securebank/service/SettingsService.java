package com.securebank.service;

import com.securebank.entity.SystemSetting;
import com.securebank.repository.SystemSettingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SettingsService {
    public static final String MEDIUM_SCORE = "risk.medium.min-score";
    public static final String HIGH_SCORE = "risk.high.min-score";
    public static final String MEDIUM_POLICY = "risk.medium.policy";

    public record Risk(int mediumMinScore, int highMinScore, String mediumPolicy) {}

    private final SystemSettingRepository settings;

    public SettingsService(SystemSettingRepository settings) {
        this.settings = settings;
    }

    public Risk risk() {
        return new Risk(Integer.parseInt(value(MEDIUM_SCORE, "30")), Integer.parseInt(value(HIGH_SCORE, "60")),
                value(MEDIUM_POLICY, "MANUAL_REVIEW"));
    }

    @Transactional
    public void put(String key, String value, Long userId) {
        SystemSetting s = settings.findById(key).orElseGet(() -> {
            SystemSetting created = new SystemSetting();
            created.setSettingKey(key);
            return created;
        });
        s.setSettingValue(value);
        s.setUpdatedBy(userId);
        settings.save(s);
    }

    private String value(String key, String fallback) {
        return settings.findById(key).map(SystemSetting::getSettingValue).orElse(fallback);
    }
}
