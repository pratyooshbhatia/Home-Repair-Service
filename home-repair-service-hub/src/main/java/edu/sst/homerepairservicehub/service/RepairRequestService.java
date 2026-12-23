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
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class RepairRequestService {

    private final RepairRequestRepository repairRequests;
    private final CustomerProfileRepository profiles;

    public RepairRequestService(RepairRequestRepository repairRequests, CustomerProfileRepository profiles) {
        this.repairRequests = repairRequests;
        this.profiles = profiles;
    }

    @Transactional
    public RepairRequestResponse create(RepairRequestCreateRequest request) {
        RepairRequest repair = new RepairRequest();
        repair.setOwner(getOwner(request.ownerId()));
        repair.setTitle(request.title().trim());
        repair.setDescription(request.description().trim());
        repair.setTags(Tags.clean(request.tags()));
        return toResponse(repairRequests.save(repair));
    }

    public List<RepairRequestResponse> findAll() {
        return repairRequests.findAll().stream().map(this::toResponse).toList();
    }

    public RepairRequestResponse findById(Long id) {
        return toResponse(getRepairRequest(id));
    }

    @Transactional
    public RepairRequestResponse replace(Long id, RepairRequestReplaceRequest request) {
        RepairRequest repair = getRepairRequest(id);
        repair.setOwner(getOwner(request.ownerId()));
        repair.setTitle(request.title().trim());
        repair.setDescription(request.description().trim());
        repair.setTags(Tags.clean(request.tags()));
        return toResponse(repairRequests.save(repair));
    }

    @Transactional
    public RepairRequestResponse patch(Long id, RepairRequestPatchRequest request) {
        RepairRequest repair = getRepairRequest(id);
        if (request.ownerId() != null) {
            repair.setOwner(getOwner(request.ownerId()));
        }
        if (request.title() != null) {
            repair.setTitle(request.title().trim());
        }
        if (request.description() != null) {
            repair.setDescription(request.description().trim());
        }
        if (request.tags() != null) {
            repair.setTags(Tags.clean(request.tags()));
        }
        return toResponse(repairRequests.save(repair));
    }

    public List<RepairRequestResponse> searchByTag(String tag) {
        return repairRequests.findDistinctByTag(tag.trim()).stream().map(this::toResponse).toList();
    }

    public List<RepairRequestResponse> findByOwnerId(Long ownerId) {
        getOwner(ownerId);
        return repairRequests.findByOwner_Id(ownerId).stream().map(this::toResponse).toList();
    }

    private RepairRequest getRepairRequest(Long id) {
        return repairRequests.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Repair request " + id + " not found"));
    }

    private CustomerProfile getOwner(Long ownerId) {
        return profiles.findById(ownerId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer profile " + ownerId + " not found"));
    }

    private RepairRequestResponse toResponse(RepairRequest repair) {
        return new RepairRequestResponse(repair.getId(), repair.getTitle(), repair.getDescription(),
                List.copyOf(repair.getTags()), repair.getOwner().getId());
    }
}
