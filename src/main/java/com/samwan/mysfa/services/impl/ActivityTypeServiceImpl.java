package com.samwan.mysfa.services.impl;

import com.samwan.mysfa.model.ActivityTypes;
import com.samwan.mysfa.repository.ActivityTypeRepository;
import com.samwan.mysfa.services.ActivityTypeService;
import org.springframework.stereotype.Service;

@Service
public class ActivityTypeServiceImpl extends AbstractBaseService<ActivityTypes, ActivityTypeRepository> implements ActivityTypeService {

    public ActivityTypeServiceImpl(ActivityTypeRepository repository) {
        super(repository);
    }
}
