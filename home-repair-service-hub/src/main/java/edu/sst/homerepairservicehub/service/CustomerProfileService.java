package edu.sst.homerepairservicehub.service;

import edu.sst.homerepairservicehub.dto.CustomerProfileCreateRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfilePatchRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfileReplaceRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfileResponse;
import edu.sst.homerepairservicehub.entity.CustomerProfile;
import edu.sst.homerepairservicehub.repository.CustomerProfileRepository;
import java.util.List;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class CustomerProfileService {

    private final CustomerProfileRepository profiles;

    public CustomerProfileService(CustomerProfileRepository profiles) {
        this.profiles = profiles;
    }

    @Transactional
    public CustomerProfileResponse create(CustomerProfileCreateRequest request) {
        checkEmailIsFree(request.email(), null);
        CustomerProfile profile = new CustomerProfile();
        profile.setName(request.name().trim());
        profile.setEmail(normalizeEmail(request.email()));
        profile.setDescription(request.description().trim());
        profile.setTags(Tags.clean(request.tags()));
        return save(profile);
    }

    public List<CustomerProfileResponse> findAll() {
        return profiles.findAll().stream().map(this::toResponse).toList();
    }

    public CustomerProfileResponse findById(Long id) {
        return toResponse(getProfile(id));
    }

    @Transactional
    public CustomerProfileResponse replace(Long id, CustomerProfileReplaceRequest request) {
        CustomerProfile profile = getProfile(id);
        checkEmailIsFree(request.email(), id);
        profile.setName(request.name().trim());
        profile.setEmail(normalizeEmail(request.email()));
        profile.setDescription(request.description().trim());
        profile.setTags(Tags.clean(request.tags()));
        return save(profile);
    }

    @Transactional
    public CustomerProfileResponse patch(Long id, CustomerProfilePatchRequest request) {
        CustomerProfile profile = getProfile(id);
        if (request.email() != null) {
            checkEmailIsFree(request.email(), id);
            profile.setEmail(normalizeEmail(request.email()));
        }
        if (request.name() != null) {
            profile.setName(request.name().trim());
        }
        if (request.description() != null) {
            profile.setDescription(request.description().trim());
        }
        if (request.tags() != null) {
            profile.setTags(Tags.clean(request.tags()));
        }
        return save(profile);
    }

    public List<CustomerProfileResponse> searchByTag(String tag) {
        return profiles.findDistinctByTag(tag.trim()).stream().map(this::toResponse).toList();
    }

    private CustomerProfile getProfile(Long id) {
        return profiles.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer profile " + id + " not found"));
    }

    private void checkEmailIsFree(String email, Long currentId) {
        profiles.findByEmailIgnoreCase(email)
                .filter(existing -> !existing.getId().equals(currentId))
                .ifPresent(existing -> {
                    throw emailConflict(null);
                });
    }

    /** Flushes now so that losing a race for the same email becomes a 409 instead of a 500. */
    private CustomerProfileResponse save(CustomerProfile profile) {
        try {
            return toResponse(profiles.saveAndFlush(profile));
        } catch (DataIntegrityViolationException e) {
            throw emailConflict(e);
        }
    }

    private static ResponseStatusException emailConflict(Throwable cause) {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Contact email is already in use", cause);
    }

    private static String normalizeEmail(String email) {
        return email.toLowerCase(Locale.ROOT);
    }

    private CustomerProfileResponse toResponse(CustomerProfile profile) {
        return new CustomerProfileResponse(profile.getId(), profile.getName(), profile.getEmail(),
                profile.getDescription(), List.copyOf(profile.getTags()));
    }
}
