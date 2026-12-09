package com.samwan.mysfa.identity.application;

import com.samwan.mysfa.identity.StaffDirectory;
import com.samwan.mysfa.identity.domain.User;
import com.samwan.mysfa.identity.domain.UserRepository;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class StaffDirectoryService implements StaffDirectory {

    private final UserRepository users;

    StaffDirectoryService(UserRepository users) {
        this.users = users;
    }

    @Override
    public Optional<UUID> userIdOf(String subject) {
        return subject == null ? Optional.empty() : users.findBySubject(subject).map(User::getId);
    }

    @Override
    public Set<UUID> reportsOf(UUID managerId) {
        return Set.copyOf(users.findReportsOf(managerId));
    }

    @Override
    public boolean isActiveUser(UUID userId) {
        return users.findById(userId).map(User::isActive).orElse(false);
    }

    @Override
    public Map<String, UUID> userIdsOf(Collection<String> subjects) {
        if (subjects.isEmpty()) {
            return Map.of();
        }
        return users.findAllBySubjectIn(Set.copyOf(subjects)).stream().collect(Collectors.toMap(User::subject, User::getId));
    }

    @Override
    public Optional<String> subjectOf(UUID userId) {
        return users.findById(userId).map(User::subject);
    }

    @Override
    public Optional<StaffContact> contactOf(UUID userId) {
        return users.findById(userId)
                .map(u -> new StaffContact(u.getId(), u.email(), u.displayName(), u.activityAlerts(), u.isActive()));
    }
}
