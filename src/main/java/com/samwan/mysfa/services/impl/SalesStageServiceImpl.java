package com.samwan.mysfa.services.impl;

import com.samwan.mysfa.model.Salestages;
import com.samwan.mysfa.repository.SaleStageRepository;
import com.samwan.mysfa.services.SalesStageService;
import org.springframework.stereotype.Service;

@Service
public class SalesStageServiceImpl extends AbstractBaseService<Salestages, SaleStageRepository> implements SalesStageService {

    public SalesStageServiceImpl(SaleStageRepository repository) {
        super(repository);
    }
}
