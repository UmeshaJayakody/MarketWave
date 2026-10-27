package com.marketwave.site.domain;

import java.util.EnumSet;
import java.util.Set;

/** What each kind of store staff may do. */
public enum StoreRole {

    OWNER(EnumSet.allOf(Permission.class)),
    MANAGER(EnumSet.of(Permission.MANAGE_PROFILE, Permission.EDIT_SITE, Permission.PUBLISH_SITE, Permission.WRITE_BLOG,
            Permission.POST_ADS)),
    /** Works on drafts and posts; a manager publishes. */
    EDITOR(EnumSet.of(Permission.EDIT_SITE, Permission.WRITE_BLOG));

    public enum Permission {
        MANAGE_PROFILE,
        EDIT_SITE,
        PUBLISH_SITE,
        WRITE_BLOG,
        MANAGE_MEMBERS,
        POST_ADS
    }

    private final Set<Permission> permissions;

    StoreRole(Set<Permission> permissions) {
        this.permissions = permissions;
    }

    public boolean can(Permission permission) {
        return permissions.contains(permission);
    }
}
