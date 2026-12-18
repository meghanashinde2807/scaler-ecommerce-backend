
package com.scaler.ecommerce.controller;

import com.scaler.ecommerce.dto.UpdateProfileRequest;
import com.scaler.ecommerce.dto.UserProfileResponse;
import com.scaler.ecommerce.service.UserProfileService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserProfileController {

    private final UserProfileService userProfileService;

    public UserProfileController(UserProfileService userProfileService) {
        this.userProfileService = userProfileService;
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> getMyProfile(
            Authentication authentication) {

        return ResponseEntity.ok(
                userProfileService.getMyProfile(authentication)
        );
    }

    @PutMapping("/me")
    public ResponseEntity<UserProfileResponse> updateMyProfile(
            @Valid @RequestBody UpdateProfileRequest request,
            Authentication authentication) {

        return ResponseEntity.ok(
                userProfileService.updateMyProfile(request, authentication)
        );
    }
}
