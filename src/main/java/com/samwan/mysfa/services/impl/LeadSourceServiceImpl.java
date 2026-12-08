package com.samwan.mysfa.services.impl;

import com.samwan.mysfa.model.OpportunitySources;
import com.samwan.mysfa.repository.LeadSourceRepository;
import com.samwan.mysfa.services.LeadSourceService;
import org.springframework.stereotype.Service;

@Service
public class LeadSourceServiceImpl extends AbstractBaseService<OpportunitySources, LeadSourceRepository> implements LeadSourceService {

    public LeadSourceServiceImpl(LeadSourceRepository repository) {
        super(repository);
    }
}
