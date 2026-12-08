package com.samwan.mysfa.controllers;

import com.samwan.mysfa.model.ActivityTypes;
import com.samwan.mysfa.services.ActivityTypeService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/activity-types")
public class ActivityTypeController extends CrudController<ActivityTypes> {

    public ActivityTypeController(ActivityTypeService service) {
        super(service);
    }
}
