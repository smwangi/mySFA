package com.samwan.mysfa.identity.application;

import com.samwan.mysfa.identity.domain.NavigationMenu;
import com.samwan.mysfa.identity.domain.NavigationMenuRepository;
import com.samwan.mysfa.identity.domain.NavigationModule;
import com.samwan.mysfa.identity.domain.NavigationModuleRepository;
import com.samwan.mysfa.identity.domain.User;
import com.samwan.mysfa.reference.ReferenceList;
import com.samwan.mysfa.reference.ReferenceLookup;
import com.samwan.mysfa.shared.persistence.Pages;
import com.samwan.mysfa.shared.domain.AlreadyExistsException;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import com.samwan.mysfa.shared.domain.NotFoundException;
import com.samwan.mysfa.shared.domain.UuidV7;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Server-driven navigation (ADR 0010): managing modules and menus, and each user's view of them. */
@Service
@Transactional
public class NavigationService {

    public record ModuleDetails(String name, String icon, String path, int position, UUID countryId,
            Set<UUID> visibleToGroupIds, boolean active) {}

    public record MenuDetails(String name, String path, int position, Set<UUID> visibleToGroupIds, boolean active) {}

    /** What one user sees: modules in order, each with its visible menus in order. */
    public record ModuleView(NavigationModule module, List<NavigationMenu> menus) {}

    private final NavigationModuleRepository modules;
    private final NavigationMenuRepository menus;
    private final UserGroupService groups;
    private final ReferenceLookup references;

    NavigationService(NavigationModuleRepository modules, NavigationMenuRepository menus, UserGroupService groups,
            ReferenceLookup references) {
        this.modules = modules;
        this.menus = menus;
        this.groups = groups;
        this.references = references;
    }

    /**
     * The navigation a user sees: active modules for their country and active groups, and within
     * them the menus for those groups. Administrators see every active entry.
     */
    @Transactional(readOnly = true)
    public List<ModuleView> navigationFor(User user, boolean administrator) {
        Set<UUID> memberOf = groups.activeGroupIds(user.groupIds());
        List<NavigationModule> visible = modules.findAllByActiveTrueOrderByPositionAsc().stream()
                .filter(m -> administrator || m.isVisibleTo(memberOf, user.countryId()))
                .toList();
        if (visible.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<NavigationMenu>> menusByModule = menus
                .findAllByModuleIdInAndActiveTrueOrderByPositionAsc(visible.stream().map(NavigationModule::getId).toList())
                .stream()
                .filter(menu -> administrator || menu.isVisibleTo(memberOf))
                .collect(Collectors.groupingBy(NavigationMenu::moduleId));
        return visible.stream().map(m -> new ModuleView(m, menusByModule.getOrDefault(m.getId(), List.of()))).toList();
    }

    // ----- modules

    @Transactional(readOnly = true)
    public List<NavigationModule> listModules(Boolean active, UUID after, int limit) {
        return Pages.after(modules, Pages.equal("active", active), after, limit);
    }

    @Transactional(readOnly = true)
    public NavigationModule getModule(UUID id) {
        return modules.findById(id).orElseThrow(() -> new NotFoundException("Navigation module", id));
    }

    public NavigationModule createModule(String code, ModuleDetails details) {
        if (modules.existsByCode(code)) {
            throw new AlreadyExistsException("Navigation module with code " + code + " already exists.");
        }
        NavigationModule module = new NavigationModule(UuidV7.next(), code, details.name(), details.icon(),
                details.path(), details.position());
        apply(module, details, null);
        return modules.save(module);
    }

    public NavigationModule updateModule(UUID id, Function<NavigationModule, ModuleDetails> edit) {
        NavigationModule module = getModule(id);
        ModuleDetails details = edit.apply(module);
        module.change(details.name(), details.icon(), details.path(), details.position());
        apply(module, details, module.countryId());
        return module;
    }

    public void deleteModule(UUID id, Consumer<NavigationModule> precondition) {
        NavigationModule module = getModule(id);
        precondition.accept(module);
        if (menus.existsByModuleId(id)) {
            throw new BusinessRuleViolation("module-has-menus", "Delete or move the module's menus first.");
        }
        modules.delete(module);
    }

    private void apply(NavigationModule module, ModuleDetails details, UUID currentCountryId) {
        references.requireUsable(ReferenceList.COUNTRIES, details.countryId(), currentCountryId, "country");
        if (!details.visibleToGroupIds().equals(module.visibleToGroupIds())) {
            groups.existing(details.visibleToGroupIds());
        }
        module.limitToCountry(details.countryId());
        module.showTo(details.visibleToGroupIds());
        module.setActive(details.active());
    }

    // ----- menus

    @Transactional(readOnly = true)
    public List<NavigationMenu> listMenus(UUID moduleId, Boolean active, UUID after, int limit) {
        return Pages.after(menus, Pages.allOf(Pages.equal("moduleId", moduleId), Pages.equal("active", active)), after, limit);
    }

    @Transactional(readOnly = true)
    public NavigationMenu getMenu(UUID id) {
        return menus.findById(id).orElseThrow(() -> new NotFoundException("Navigation menu", id));
    }

    public NavigationMenu createMenu(UUID moduleId, String code, MenuDetails details) {
        if (modules.findById(moduleId).isEmpty()) {
            throw new BusinessRuleViolation("unknown-module", "There is no navigation module " + moduleId + ".");
        }
        if (menus.existsByModuleIdAndCode(moduleId, code)) {
            throw new AlreadyExistsException("The module already has a menu with code " + code + ".");
        }
        NavigationMenu menu = new NavigationMenu(UuidV7.next(), moduleId, code, details.name(), details.path(), details.position());
        apply(menu, details);
        return menus.save(menu);
    }

    public NavigationMenu updateMenu(UUID id, Function<NavigationMenu, MenuDetails> edit) {
        NavigationMenu menu = getMenu(id);
        MenuDetails details = edit.apply(menu);
        menu.change(details.name(), details.path(), details.position());
        apply(menu, details);
        return menu;
    }

    public void deleteMenu(UUID id, Consumer<NavigationMenu> precondition) {
        NavigationMenu menu = getMenu(id);
        precondition.accept(menu);
        menus.delete(menu);
    }

    private void apply(NavigationMenu menu, MenuDetails details) {
        if (!details.visibleToGroupIds().equals(menu.visibleToGroupIds())) {
            groups.existing(details.visibleToGroupIds());
        }
        menu.showTo(details.visibleToGroupIds());
        menu.setActive(details.active());
    }
}
