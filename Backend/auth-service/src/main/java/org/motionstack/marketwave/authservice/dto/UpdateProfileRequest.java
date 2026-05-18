package org.motionstack.marketwave.authservice.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateProfileRequest {
    @Size(max = 100)
    private String firstName;
    @Size(max = 100)
    private String lastName;
    private String phone;
    private String country;
    private String city;
    private String address;
    private String avatarUrl;
}
