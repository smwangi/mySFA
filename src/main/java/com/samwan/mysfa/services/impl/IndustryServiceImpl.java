package com.samwan.mysfa.services.impl;

import com.samwan.mysfa.model.Industries;
import com.samwan.mysfa.repository.SectorRepository;
import com.samwan.mysfa.services.IndustryService;
import org.springframework.stereotype.Service;

@Service
public class IndustryServiceImpl extends AbstractBaseService<Industries, SectorRepository> implements IndustryService {

    public IndustryServiceImpl(SectorRepository repository) {
        super(repository);
    }
}
