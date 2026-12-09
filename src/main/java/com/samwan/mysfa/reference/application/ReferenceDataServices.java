package com.samwan.mysfa.reference.application;

import com.samwan.mysfa.reference.domain.AccountRating;
import com.samwan.mysfa.reference.domain.AccountRatingRepository;
import com.samwan.mysfa.reference.domain.AccountType;
import com.samwan.mysfa.reference.domain.AccountTypeRepository;
import com.samwan.mysfa.reference.domain.ActivityType;
import com.samwan.mysfa.reference.domain.ActivityTypeRepository;
import com.samwan.mysfa.reference.domain.ContactType;
import com.samwan.mysfa.reference.domain.ContactTypeRepository;
import com.samwan.mysfa.reference.domain.Country;
import com.samwan.mysfa.reference.domain.CountryRepository;
import com.samwan.mysfa.reference.domain.Department;
import com.samwan.mysfa.reference.domain.DepartmentRepository;
import com.samwan.mysfa.reference.domain.Industry;
import com.samwan.mysfa.reference.domain.IndustryRepository;
import com.samwan.mysfa.reference.domain.LeadSource;
import com.samwan.mysfa.reference.domain.LeadSourceRepository;
import com.samwan.mysfa.reference.domain.OpportunityType;
import com.samwan.mysfa.reference.domain.OpportunityTypeRepository;
import com.samwan.mysfa.reference.domain.ProductCategory;
import com.samwan.mysfa.reference.domain.ProductCategoryRepository;
import com.samwan.mysfa.reference.domain.RegionRepository;
import com.samwan.mysfa.reference.domain.SalesStage;
import com.samwan.mysfa.reference.domain.SalesStageRepository;
import com.samwan.mysfa.reference.domain.VisitMode;
import com.samwan.mysfa.reference.domain.VisitModeRepository;
import com.samwan.mysfa.reference.ReferenceList;
import com.samwan.mysfa.reference.ReferenceLookup;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** One {@link ReferenceItemService} per reference list. Inject them by type, e.g. {@code ReferenceItemService<Industry>}. */
@Configuration(proxyBeanMethods = false)
class ReferenceDataServices {

    @Bean
    ReferenceItemService<AccountType> accountTypes(AccountTypeRepository repository) {
        return new ReferenceItemService<>(repository, "Account type");
    }

    @Bean
    ReferenceItemService<AccountRating> accountRatings(AccountRatingRepository repository) {
        return new ReferenceItemService<>(repository, "Account rating");
    }

    @Bean
    ReferenceItemService<ActivityType> activityTypes(ActivityTypeRepository repository) {
        return new ReferenceItemService<>(repository, "Activity type");
    }

    @Bean
    ReferenceItemService<ContactType> contactTypes(ContactTypeRepository repository) {
        return new ReferenceItemService<>(repository, "Contact type");
    }

    @Bean
    ReferenceItemService<Department> departments(DepartmentRepository repository) {
        return new ReferenceItemService<>(repository, "Department");
    }

    @Bean
    ReferenceItemService<Industry> industries(IndustryRepository repository) {
        return new ReferenceItemService<>(repository, "Industry");
    }

    @Bean
    ReferenceItemService<LeadSource> leadSources(LeadSourceRepository repository) {
        return new ReferenceItemService<>(repository, "Lead source");
    }

    @Bean
    ReferenceItemService<OpportunityType> opportunityTypes(OpportunityTypeRepository repository) {
        return new ReferenceItemService<>(repository, "Opportunity type");
    }

    @Bean
    ReferenceItemService<ProductCategory> productCategories(ProductCategoryRepository repository) {
        return new ReferenceItemService<>(repository, "Product category");
    }

    @Bean
    ReferenceItemService<VisitMode> visitModes(VisitModeRepository repository) {
        return new ReferenceItemService<>(repository, "Visit mode");
    }

    @Bean
    ReferenceItemService<Country> countries(CountryRepository repository) {
        return new ReferenceItemService<>(repository, "Country");
    }

    @Bean
    ReferenceItemService<SalesStage> salesStages(SalesStageRepository repository) {
        return new ReferenceItemService<>(repository, "Sales stage");
    }

    @Bean
    RegionService regions(RegionRepository repository, ReferenceItemService<Country> countries) {
        return new RegionService(repository, countries);
    }

    @Bean
    ReferenceLookup referenceLookup(AccountRatingRepository accountRatings, AccountTypeRepository accountTypes,
            ActivityTypeRepository activityTypes, ContactTypeRepository contactTypes, CountryRepository countries,
            DepartmentRepository departments, IndustryRepository industries, LeadSourceRepository leadSources,
            OpportunityTypeRepository opportunityTypes, ProductCategoryRepository productCategories,
            RegionRepository regions, SalesStageRepository salesStages, VisitModeRepository visitModes) {
        return new ReferenceLookupService(Map.ofEntries(
                Map.entry(ReferenceList.ACCOUNT_RATINGS, accountRatings),
                Map.entry(ReferenceList.ACCOUNT_TYPES, accountTypes),
                Map.entry(ReferenceList.ACTIVITY_TYPES, activityTypes),
                Map.entry(ReferenceList.CONTACT_TYPES, contactTypes),
                Map.entry(ReferenceList.COUNTRIES, countries),
                Map.entry(ReferenceList.DEPARTMENTS, departments),
                Map.entry(ReferenceList.INDUSTRIES, industries),
                Map.entry(ReferenceList.LEAD_SOURCES, leadSources),
                Map.entry(ReferenceList.OPPORTUNITY_TYPES, opportunityTypes),
                Map.entry(ReferenceList.PRODUCT_CATEGORIES, productCategories),
                Map.entry(ReferenceList.REGIONS, regions),
                Map.entry(ReferenceList.SALES_STAGES, salesStages),
                Map.entry(ReferenceList.VISIT_MODES, visitModes)), regions, salesStages);
    }
}
