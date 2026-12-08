package com.samwan.mysfa.services.impl;

import com.samwan.mysfa.model.VisitModes;
import com.samwan.mysfa.repository.VisitModeRepository;
import com.samwan.mysfa.services.VisitModeService;
import org.springframework.stereotype.Service;

@Service
public class VisitModeServiceImpl extends AbstractBaseService<VisitModes, VisitModeRepository> implements VisitModeService {

    public VisitModeServiceImpl(VisitModeRepository repository) {
        super(repository);
    }
}
