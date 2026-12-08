package com.samwan.mysfa.services.impl;

import com.samwan.mysfa.model.AccountTypes;
import com.samwan.mysfa.repository.AccountTypeRepository;
import com.samwan.mysfa.services.AccountTypeService;
import org.springframework.stereotype.Service;

@Service
public class AccountTypeServiceImpl extends AbstractBaseService<AccountTypes, AccountTypeRepository> implements AccountTypeService {

    public AccountTypeServiceImpl(AccountTypeRepository repository) {
        super(repository);
    }
}
