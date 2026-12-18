package org.example.service;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Фильтры users.search. {@code null} значит, что фильтр не задан.
 *
 * @param sex 1 женский, 2 мужской
 * @param age точный возраст (age_from = age_to)
 */
public record UserSearchQuery(long cityId, Integer sex, Integer age, Integer birthMonth) {

    public static UserSearchQuery inCity(long cityId) {
        return new UserSearchQuery(cityId, null, null, null);
    }

    public UserSearchQuery withSex(int sex) {
        return new UserSearchQuery(cityId, sex, age, birthMonth);
    }

    public UserSearchQuery withAge(int age) {
        return new UserSearchQuery(cityId, sex, age, birthMonth);
    }

    public UserSearchQuery withBirthMonth(int month) {
        return new UserSearchQuery(cityId, sex, age, month);
    }

    public Map<String, Object> toParams() {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("city", cityId);
        params.put("sex", sex);
        params.put("age_from", age);
        params.put("age_to", age);
        params.put("birth_month", birthMonth);
        return params;
    }
}
