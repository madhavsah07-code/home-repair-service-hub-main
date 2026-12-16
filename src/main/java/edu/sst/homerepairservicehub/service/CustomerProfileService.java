package edu.sst.homerepairservicehub.service;

import edu.sst.homerepairservicehub.dto.CustomerProfileCreateRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfilePatchRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfileReplaceRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfileResponse;
import edu.sst.homerepairservicehub.entity.CustomerProfile;
import edu.sst.homerepairservicehub.repository.CustomerProfileRepository;
import java.util.List;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Business logic and DTO mapping for customer profiles.
 */
@Service
public class CustomerProfileService {

    private final CustomerProfileRepository customerProfileRepository;

    public CustomerProfileService(CustomerProfileRepository customerProfileRepository) {
        this.customerProfileRepository = customerProfileRepository;
    }

    @Transactional
    public CustomerProfileResponse create(CustomerProfileCreateRequest request) {
        String name = RequestInputSupport.requireNonBlank(request.name(), "name");
        String email = RequestInputSupport.requireNonBlank(request.email(), "email");
        String description = RequestInputSupport.requireNonBlank(request.description(), "description");
        Set<String> tags = RequestInputSupport.normalizeRequiredTags(request.tags());

        ensureEmailAvailable(email, null);

        CustomerProfile profile = new CustomerProfile(name, email, description, tags);
        return toResponse(saveWithConflictGuard(profile));
    }

    @Transactional(readOnly = true)
    public List<CustomerProfileResponse> findAll() {
        return customerProfileRepository.findAll(Sort.by(Sort.Direction.ASC, "id"))
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CustomerProfileResponse findById(Long id) {
        return toResponse(findEntityOrThrow(id));
    }

    @Transactional
    public CustomerProfileResponse replace(Long id, CustomerProfileReplaceRequest request) {
        CustomerProfile existing = findEntityOrThrow(id);

        String name = RequestInputSupport.requireNonBlank(request.name(), "name");
        String email = RequestInputSupport.requireNonBlank(request.email(), "email");
        String description = RequestInputSupport.requireNonBlank(request.description(), "description");
        Set<String> tags = RequestInputSupport.normalizeRequiredTags(request.tags());

        ensureEmailAvailable(email, id);

        existing.setName(name);
        existing.setEmail(email);
        existing.setDescription(description);
        existing.setTags(tags);

        return toResponse(saveWithConflictGuard(existing));
    }

    @Transactional
    public CustomerProfileResponse patch(Long id, CustomerProfilePatchRequest request) {
        CustomerProfile existing = findEntityOrThrow(id);

        if (request.name() != null) {
            existing.setName(RequestInputSupport.requireNonBlank(request.name(), "name"));
        }
        if (request.email() != null) {
            String email = RequestInputSupport.requireNonBlank(request.email(), "email");
            ensureEmailAvailable(email, id);
            existing.setEmail(email);
        }
        if (request.description() != null) {
            existing.setDescription(RequestInputSupport.requireNonBlank(request.description(), "description"));
        }
        if (request.tags() != null) {
            existing.setTags(RequestInputSupport.normalizeRequiredTags(request.tags()));
        }

        return toResponse(saveWithConflictGuard(existing));
    }

    @Transactional(readOnly = true)
    public List<CustomerProfileResponse> searchByTag(String tag) {
        String normalizedTag = RequestInputSupport.requireNonBlank(tag, "tag");
        return customerProfileRepository.findDistinctByTag(normalizedTag)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private CustomerProfile findEntityOrThrow(Long id) {
        return customerProfileRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Customer profile not found: " + id));
    }

    private void ensureEmailAvailable(String email, Long currentProfileId) {
        customerProfileRepository.findByEmailIgnoreCase(email)
                .filter(found -> !found.getId().equals(currentProfileId))
                .ifPresent(conflict -> {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT, "Contact email already in use: " + email);
                });
    }

    private CustomerProfile saveWithConflictGuard(CustomerProfile profile) {
        try {
            return customerProfileRepository.saveAndFlush(profile);
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Contact email already in use: " + profile.getEmail(), ex);
        }
    }

    private CustomerProfileResponse toResponse(CustomerProfile profile) {
        return new CustomerProfileResponse(
                profile.getId(),
                profile.getName(),
                profile.getEmail(),
                profile.getDescription(),
                List.copyOf(profile.getTags())
        );
    }
}
