package com.marketwave.site.application;

import com.marketwave.commons.core.error.ForbiddenException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.site.domain.Store;
import com.marketwave.site.domain.StoreMember;
import com.marketwave.site.domain.StoreMemberRepository;
import com.marketwave.site.domain.StoreRepository;
import com.marketwave.site.domain.StoreRole.Permission;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Who may do what to a store. Non-members get 404 (the store's private side does not exist
 * for them); members without the permission get 403 naming what they cannot do.
 */
@Component
public class StoreAccess {

    private final StoreRepository stores;
    private final StoreMemberRepository members;

    public StoreAccess(StoreRepository stores, StoreMemberRepository members) {
        this.stores = stores;
        this.members = members;
    }

    public record Granted(Store store, StoreMember member) {
    }

    public Granted require(UUID storeId, UUID userId, Permission permission) {
        StoreMember member = members.find(storeId, userId).orElseThrow(() -> new NotFoundException("Store", storeId));
        if (!member.role().can(permission)) {
            throw new ForbiddenException("STORE_PERMISSION_REQUIRED",
                    "Your role (" + member.role().name().toLowerCase() + ") cannot " + describe(permission));
        }
        Store store = stores.findById(storeId).orElseThrow(() -> new NotFoundException("Store", storeId));
        return new Granted(store, member);
    }

    private static String describe(Permission permission) {
        return switch (permission) {
            case MANAGE_PROFILE -> "change the store profile";
            case EDIT_SITE -> "edit the website";
            case PUBLISH_SITE -> "publish the website";
            case WRITE_BLOG -> "write blog posts";
            case MANAGE_MEMBERS -> "manage staff";
            case POST_ADS -> "post ads for the store";
        };
    }
}
