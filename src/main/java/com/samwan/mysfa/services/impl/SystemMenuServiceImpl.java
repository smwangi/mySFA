package com.samwan.mysfa.services.impl;

import com.samwan.mysfa.model.SystemMenus;
import com.samwan.mysfa.repository.SystemMenuRepository;
import com.samwan.mysfa.services.SystemMenuService;
import org.springframework.stereotype.Service;

@Service
public class SystemMenuServiceImpl extends AbstractBaseService<SystemMenus, SystemMenuRepository> implements SystemMenuService {

    public SystemMenuServiceImpl(SystemMenuRepository repository) {
        super(repository);
    }
}
