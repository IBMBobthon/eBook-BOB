package com.bob.ebookstore.service;

import com.bob.ebookstore.dto.UserProfile;
import com.bob.ebookstore.exception.ResourceNotFoundException;
import com.bob.ebookstore.mapper.DtoMapper;
import com.bob.ebookstore.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository users;
    private final DtoMapper mapper;

    @Transactional(readOnly = true)
    public UserProfile getProfile(Long userId) {
        return users.findById(userId)
                .map(mapper::toProfile)
                .orElseThrow(() -> ResourceNotFoundException.of("User", userId));
    }
}
