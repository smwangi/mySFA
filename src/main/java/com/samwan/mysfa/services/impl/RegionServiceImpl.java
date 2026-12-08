package com.samwan.mysfa.services.impl;

import com.samwan.mysfa.model.Regions;
import com.samwan.mysfa.repository.RegionRepository;
import com.samwan.mysfa.services.RegionService;
import org.springframework.stereotype.Service;

@Service
public class RegionServiceImpl extends AbstractBaseService<Regions, RegionRepository> implements RegionService {

    public RegionServiceImpl(RegionRepository repository) {
        super(repository);
    }
}
