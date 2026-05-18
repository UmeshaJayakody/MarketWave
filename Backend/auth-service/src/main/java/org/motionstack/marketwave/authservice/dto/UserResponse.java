package org.motionstack.marketwave.authservice.dto;

import lombok.Data;
import org.motionstack.marketwave.authservice.entity.User;

import java.time.Instant;
import java.util.UUID;

@Data
public class UserResponse {
    private UUID id;
    private String firstName;
    private String lastName;
    private String email;
    private String phone;
    private String role;
    private String country;
    private String city;
    private String address;
    private String avatarUrl;
    private String status;
    private boolean emailVerified;
    private Instant createdAt;

    public static UserResponse from(User user) {
        UserResponse r = new UserResponse();
        r.id = user.getId();
        r.firstName = user.getFirstName();
        r.lastName = user.getLastName();
        r.email = user.getEmail();
        r.phone = user.getPhone();
        r.role = user.getRole();
        r.country = user.getCountry();
        r.city = user.getCity();
        r.address = user.getAddress();
        r.avatarUrl = user.getAvatarUrl();
        r.status = user.getStatus();
        r.emailVerified = user.isEmailVerified();
        r.createdAt = user.getCreatedAt();
        return r;
    }
}
