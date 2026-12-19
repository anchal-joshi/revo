package com.revo.user.controller;

import com.revo.common.api.ApiResponse;
import com.revo.security.AuthenticatedUser;
import com.revo.user.dto.InterestsResponse;
import com.revo.user.dto.MyProfileResponse;
import com.revo.user.dto.UpdateInterestsRequest;
import com.revo.user.dto.UpdateProfileRequest;
import com.revo.user.service.UserProfileService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.revo.user.dto.PublicProfileResponse;
import org.springframework.web.bind.annotation.PathVariable;
import java.util.UUID;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import com.revo.auth.service.RefreshCookieFactory;
import com.revo.user.dto.AccountDeletionResponse;
import com.revo.user.dto.DeleteAccountRequest;
import com.revo.user.service.AccountDeletionService;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.DeleteMapping;
@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserProfileService profileService;
    private final AccountDeletionService deletionService;
    private final RefreshCookieFactory cookieFactory;

    public UserController(UserProfileService profileService,
                          AccountDeletionService deletionService,
                          RefreshCookieFactory cookieFactory) {
        this.profileService = profileService;
        this.deletionService = deletionService;
        this.cookieFactory = cookieFactory;
    }
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<MyProfileResponse>> getMyProfile(
            @AuthenticationPrincipal AuthenticatedUser principal) {
        return ResponseEntity.ok(ApiResponse.success("Profile retrieved",
                profileService.getMyProfile(principal.id())));
    }

    @PutMapping("/me")
    public ResponseEntity<ApiResponse<MyProfileResponse>> updateMyProfile(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody UpdateProfileRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Profile updated",
                profileService.updateMyProfile(principal.id(), request)));
    }

    @GetMapping("/me/interests")
    public ResponseEntity<ApiResponse<InterestsResponse>> getMyInterests(
            @AuthenticationPrincipal AuthenticatedUser principal) {
        return ResponseEntity.ok(ApiResponse.success("Interests retrieved",
                profileService.getMyInterests(principal.id())));
    }

    @PutMapping("/me/interests")
    public ResponseEntity<ApiResponse<InterestsResponse>> replaceMyInterests(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody UpdateInterestsRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Interests updated",
                profileService.replaceMyInterests(principal.id(), request)));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<ApiResponse<PublicProfileResponse>> getPublicProfile(@PathVariable UUID userId) {
        return ResponseEntity.ok(ApiResponse.success("Profile retrieved",
                profileService.getPublicProfile(userId)));
    }

    @PatchMapping(value = "/me/profile-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<MyProfileResponse>> updateProfileImage(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(ApiResponse.success("Profile image updated",
                profileService.updateProfileImage(principal.id(), file)));
    }

    @DeleteMapping("/me")
    public ResponseEntity<ApiResponse<AccountDeletionResponse>> deleteMyAccount(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody DeleteAccountRequest request) {
        AccountDeletionResponse result = deletionService.delete(principal.id(), request.password());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookieFactory.clear().toString())
                .body(ApiResponse.success("Your account has been deleted.", result));
    }
}