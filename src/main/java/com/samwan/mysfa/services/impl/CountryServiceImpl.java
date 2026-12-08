package com.samwan.mysfa.services.impl;

import com.samwan.mysfa.model.Countries;
import com.samwan.mysfa.repository.CountryRepository;
import com.samwan.mysfa.services.CountryService;
import org.springframework.stereotype.Service;

@Service
public class CountryServiceImpl extends AbstractBaseService<Countries, CountryRepository> implements CountryService {

    public CountryServiceImpl(CountryRepository repository) {
        super(repository);
    }
}
