package org.example.stats.model;

public record ReportUser(long id, String firstName, String lastName, String profileUrl) {

    public static ReportUser of(long id, String firstName, String lastName) {
        return new ReportUser(id, firstName, lastName, "https://vk.com/id" + id);
    }

    public String fullName() {
        return firstName + " " + lastName;
    }
}
