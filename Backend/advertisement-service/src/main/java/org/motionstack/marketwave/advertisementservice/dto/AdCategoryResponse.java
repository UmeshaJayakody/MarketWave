package org.motionstack.marketwave.advertisementservice.dto;

import lombok.Data;

@Data
public class AdCategoryResponse {
    private Long id;
    private String name;
    private String iconName;
    private Integer sortOrder;
}
