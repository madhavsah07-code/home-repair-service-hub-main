package edu.sst.homerepairservicehub.service;

import edu.sst.homerepairservicehub.dto.RepairRequestCreateRequest;
import edu.sst.homerepairservicehub.dto.RepairRequestPatchRequest;
import edu.sst.homerepairservicehub.dto.RepairRequestReplaceRequest;
import edu.sst.homerepairservicehub.dto.RepairRequestResponse;
import edu.sst.homerepairservicehub.entity.CustomerProfile;
import edu.sst.homerepairservicehub.entity.RepairRequest;
import edu.sst.homerepairservicehub.repository.CustomerProfileRepository;
import edu.sst.homerepairservicehub.repository.RepairRequestRepository;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Business logic and DTO mapping for repair request listings.
 */
@Service
public class RepairRequestService {

    private final RepairRequestRepository repairRequestRepository;
    private final CustomerProfileRepository customerProfileRepository;

    public RepairRequestService(
            RepairRequestRepository repairRequestRepository,
            CustomerProfileRepository customerProfileRepository
    ) {
        this.repairRequestRepository = repairRequestRepository;
        this.customerProfileRepository = customerProfileRepository;
    }

    @Transactional
    public RepairRequestResponse create(RepairRequestCreateRequest request) {
        CustomerProfile owner = customerProfileRepository.findById(request.customerId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Customer profile not found: " + request.customerId()));

        String title = RequestInputSupport.requireNonBlank(request.title(), "title");
        String description = RequestInputSupport.requireNonBlank(request.description(), "description");
        Set<String> tags = RequestInputSupport.normalizeRequiredTags(request.tags());

        RepairRequest listing = new RepairRequest(title, description, tags, owner);
        return toResponse(repairRequestRepository.saveAndFlush(listing));
    }

    @Transactional(readOnly = true)
    public List<RepairRequestResponse> findAll() {
        return repairRequestRepository.findAll(Sort.by(Sort.Direction.ASC, "id"))
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public RepairRequestResponse findById(Long id) {
        return toResponse(findEntityOrThrow(id));
    }

    @Transactional
    public RepairRequestResponse replace(Long id, RepairRequestReplaceRequest request) {
        RepairRequest existing = findEntityOrThrow(id);

        existing.setTitle(RequestInputSupport.requireNonBlank(request.title(), "title"));
        existing.setDescription(RequestInputSupport.requireNonBlank(request.description(), "description"));
        existing.setTags(RequestInputSupport.normalizeRequiredTags(request.tags()));

        return toResponse(repairRequestRepository.saveAndFlush(existing));
    }

    @Transactional
    public RepairRequestResponse patch(Long id, RepairRequestPatchRequest request) {
        RepairRequest existing = findEntityOrThrow(id);

        if (request.title() != null) {
            existing.setTitle(RequestInputSupport.requireNonBlank(request.title(), "title"));
        }
        if (request.description() != null) {
            existing.setDescription(RequestInputSupport.requireNonBlank(request.description(), "description"));
        }
        if (request.tags() != null) {
            existing.setTags(RequestInputSupport.normalizeRequiredTags(request.tags()));
        }

        return toResponse(repairRequestRepository.saveAndFlush(existing));
    }

    @Transactional(readOnly = true)
    public List<RepairRequestResponse> searchByTag(String tag) {
        String normalizedTag = RequestInputSupport.requireNonBlank(tag, "tag");
        return repairRequestRepository.findDistinctByTag(normalizedTag)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RepairRequestResponse> findByOwnerId(Long ownerId) {
        if (!customerProfileRepository.existsById(ownerId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Customer profile not found: " + ownerId);
        }
        return repairRequestRepository.findByOwner_Id(ownerId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private RepairRequest findEntityOrThrow(Long id) {
        return repairRequestRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Repair request not found: " + id));
    }

    private RepairRequestResponse toResponse(RepairRequest repairRequest) {
        return new RepairRequestResponse(
                repairRequest.getId(),
                repairRequest.getTitle(),
                repairRequest.getDescription(),
                List.copyOf(repairRequest.getTags()),
                repairRequest.getOwner().getId()
        );
    }
}
