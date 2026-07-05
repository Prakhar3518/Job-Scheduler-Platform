package com.platform.api.security;

import com.platform.api.repository.OrganizationMembershipRepository;
import com.platform.common.enums.OrgRole;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/**
 * Referenced from @PreAuthorize("@orgAccess.isMember(#organizationId, authentication)")
 * on controller methods. This is deliberately a bean method invoked via SpEL
 * rather than logic duplicated inside every service method, for one reason:
 * a global platform ADMIN must be able to access any organization's data for
 * support/moderation purposes, and encoding "ADMIN bypasses org membership"
 * once here means no individual service method can forget that rule.
 *
 * Bean name "orgAccess" matches the SpEL reference — Spring resolves
 * @PreAuthorize bean references by bean name, not by type, so renaming this
 * class without updating every @PreAuthorize string would silently break at
 * runtime (fails with a SpelEvaluationException, not a compile error) —
 * flagging this brittleness explicitly rather than pretending it's safe to
 * refactor casually.
 */
@Component("orgAccess")
@RequiredArgsConstructor
public class OrganizationAccessService {

    private final OrganizationMembershipRepository membershipRepository;

    public boolean isMember(Long organizationId, Authentication authentication) {
        if (isPlatformAdmin(authentication)) {
            return true;
        }
        Long userId = currentUserId(authentication);
        return membershipRepository.existsByOrganizationIdAndUserId(organizationId, userId);
    }

    public boolean isOrgAdmin(Long organizationId, Authentication authentication) {
        if (isPlatformAdmin(authentication)) {
            return true;
        }
        Long userId = currentUserId(authentication);
        return membershipRepository.findByOrganizationIdAndUserId(organizationId, userId)
                .map(m -> m.getOrgRole() == OrgRole.ORG_ADMIN)
                .orElse(false);
    }

    private boolean isPlatformAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }

    private Long currentUserId(Authentication authentication) {
        return ((UserPrincipal) authentication.getPrincipal()).getId();
    }
}
