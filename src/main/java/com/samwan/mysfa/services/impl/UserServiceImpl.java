package com.samwan.mysfa.services.impl;

import com.samwan.mysfa.model.Users;
import com.samwan.mysfa.repository.UserRepository;
import com.samwan.mysfa.services.UserService;
import org.springframework.stereotype.Service;

@Service
public class UserServiceImpl extends AbstractBaseService<Users, UserRepository> implements UserService {

    public UserServiceImpl(UserRepository repository) {
        super(repository);
    }
}
