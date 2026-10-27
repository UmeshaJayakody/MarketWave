package com.marketwave.site.domain;

import com.marketwave.site.domain.StoreRole.Permission;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class StoreRoleTest {

    @ParameterizedTest(name = "{0} can {1}: {2}")
    @CsvSource({
            "OWNER, MANAGE_MEMBERS, true",
            "OWNER, PUBLISH_SITE, true",
            "MANAGER, PUBLISH_SITE, true",
            "MANAGER, MANAGE_MEMBERS, false",
            "MANAGER, POST_ADS, true",
            "EDITOR, EDIT_SITE, true",
            "EDITOR, WRITE_BLOG, true",
            "EDITOR, PUBLISH_SITE, false",
            "EDITOR, MANAGE_PROFILE, false",
            "EDITOR, POST_ADS, false",
    })
    void permissions(StoreRole role, Permission permission, boolean allowed) {
        assertThat(role.can(permission)).isEqualTo(allowed);
    }
}
