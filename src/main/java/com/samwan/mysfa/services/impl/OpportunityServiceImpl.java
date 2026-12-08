package com.samwan.mysfa.services.impl;

import com.samwan.mysfa.model.Opportunities;
import com.samwan.mysfa.repository.OpportunityRepository;
import com.samwan.mysfa.services.OpportunityService;
import org.springframework.stereotype.Service;

@Service
public class OpportunityServiceImpl extends AbstractBaseService<Opportunities, OpportunityRepository> implements OpportunityService {

    public OpportunityServiceImpl(OpportunityRepository repository) {
        super(repository);
    }
}
