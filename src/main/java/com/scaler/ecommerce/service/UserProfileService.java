
package com.scaler.ecommerce.service;

import com.scaler.ecommerce.dto.UpdateProfileRequest;
import com.scaler.ecommerce.dto.UserProfileResponse;
import com.scaler.ecommerce.entity.User;
import com.scaler.ecommerce.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserProfileService {

    private final UserRepository userRepository;

    public UserProfileService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getMyProfile(Authentication authentication) {

        User user = getLoggedInUser(authentication);

        return convertToResponse(user);
    }

    @Transactional
    public UserProfileResponse updateMyProfile(
            UpdateProfileRequest request,
            Authentication authentication) {

        User user = getLoggedInUser(authentication);

        user.setName(request.name().trim());

        User updatedUser = userRepository.save(user);

        return convertToResponse(updatedUser);
    }

    private User getLoggedInUser(Authentication authentication) {

        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));
    }

    private UserProfileResponse convertToResponse(User user) {

        return new UserProfileResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.getCreatedAt()
        );
    }
}
