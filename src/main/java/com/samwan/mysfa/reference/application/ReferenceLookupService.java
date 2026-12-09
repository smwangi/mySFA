package com.samwan.mysfa.reference.application;

import com.samwan.mysfa.reference.ReferenceList;
import com.samwan.mysfa.reference.ReferenceLookup;
import com.samwan.mysfa.reference.domain.ReferenceItem;
import com.samwan.mysfa.reference.domain.ReferenceItemRepository;
import com.samwan.mysfa.reference.domain.Region;
import com.samwan.mysfa.reference.domain.RegionRepository;
import com.samwan.mysfa.reference.domain.SalesStageRepository;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

/** Implements {@link ReferenceLookup} over every list's repository. */
@Transactional(readOnly = true)
public class ReferenceLookupService implements ReferenceLookup {

    private final Map<ReferenceList, ReferenceItemRepository<? extends ReferenceItem>> repositories;
    private final RegionRepository regions;
    private final SalesStageRepository stages;

    public ReferenceLookupService(Map<ReferenceList, ReferenceItemRepository<? extends ReferenceItem>> repositories,
            RegionRepository regions, SalesStageRepository stages) {
        this.stages = stages;
        this.repositories = new EnumMap<>(repositories);
        if (this.repositories.size() != ReferenceList.values().length) {
            throw new IllegalArgumentException("Every reference list needs a repository");
        }
        this.regions = regions;
    }

    @Override
    public Optional<ItemState> find(ReferenceList list, UUID id) {
        return repositories.get(list).findById(id).map(item -> new ItemState(item.getId(), item.code(), item.isActive()));
    }

    @Override
    public Optional<UUID> countryOfRegion(UUID regionId) {
        return regions.findById(regionId).map(Region::countryId);
    }

    @Override
    public Optional<SalesStageState> salesStage(UUID stageId) {
        return stages.findById(stageId).map(s -> new SalesStageState(s.getId(), s.code(), s.name(), s.isActive(),
                s.outcome().name(), s.probability(), s.position()));
    }
}
