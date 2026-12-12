package com.blossom.shop.user;

import com.blossom.shop.shared.error.ApiException;
import com.blossom.shop.shared.error.ErrorCode;
import org.springframework.stereotype.Service;

@Service
public class UserApi {

    private final UserRepository repository;

    public UserApi(UserRepository repository) {
        this.repository = repository;
    }

    public void requireExists(Long userId) {
        if (!repository.existsById(userId)) {
            throw new ApiException(ErrorCode.USER_NOT_FOUND, "User not found");
        }
    }
}
