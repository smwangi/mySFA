package com.samwan.mysfa.services.impl;

import com.samwan.mysfa.model.Usergroups;
import com.samwan.mysfa.repository.RoleRepository;
import com.samwan.mysfa.services.RoleService;
import org.springframework.stereotype.Service;

@Service
public class RoleServiceImpl extends AbstractBaseService<Usergroups, RoleRepository> implements RoleService {

    public RoleServiceImpl(RoleRepository repository) {
        super(repository);
    }
}
