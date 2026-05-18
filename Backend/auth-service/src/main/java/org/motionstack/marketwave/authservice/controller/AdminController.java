package org.motionstack.marketwave.authservice.controller;

import lombok.RequiredArgsConstructor;
import org.motionstack.marketwave.authservice.dto.UserResponse;
import org.motionstack.marketwave.authservice.entity.User;
import org.motionstack.marketwave.authservice.exception.NotFoundException;
import org.motionstack.marketwave.authservice.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final UserRepository userRepo;

    @GetMapping("/users")
    public Page<UserResponse> listUsers(@PageableDefault(size = 20) Pageable pageable) {
        return userRepo.findAll(pageable).map(UserResponse::from);
    }

    @PatchMapping("/users/{id}")
    public UserResponse updateUser(@PathVariable UUID id, @RequestBody Map<String, String> body) {
        User user = userRepo.findById(id).orElseThrow(() -> new NotFoundException("User not found"));
        if (body.containsKey("status")) user.setStatus(body.get("status"));
        if (body.containsKey("role")) user.setRole(body.get("role"));
        return UserResponse.from(userRepo.save(user));
    }

    @GetMapping("/stats")
    public Map<String, Object> getStats() {
        long totalUsers = userRepo.count();
        return Map.of(
                "totalUsers", totalUsers
        );
    }
}
