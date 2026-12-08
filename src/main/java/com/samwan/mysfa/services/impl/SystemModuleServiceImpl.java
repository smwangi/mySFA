package com.samwan.mysfa.services.impl;

import com.samwan.mysfa.model.SystemModules;
import com.samwan.mysfa.repository.SystemModuleRepository;
import com.samwan.mysfa.services.SystemModuleService;
import org.springframework.stereotype.Service;

@Service
public class SystemModuleServiceImpl extends AbstractBaseService<SystemModules, SystemModuleRepository> implements SystemModuleService {

    public SystemModuleServiceImpl(SystemModuleRepository repository) {
        super(repository);
    }
}
