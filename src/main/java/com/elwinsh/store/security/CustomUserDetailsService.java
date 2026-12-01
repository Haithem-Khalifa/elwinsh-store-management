package com.elwinsh.store.security;

import com.elwinsh.store.entity.User;
import com.elwinsh.store.repository.UserRepository;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user =
                userRepository
                        .findByUsernameWithBranch(username)
                        .orElseThrow(
                                () -> new UsernameNotFoundException("User not found: " + username));

        return new CustomUserDetails(user);
    }
}
