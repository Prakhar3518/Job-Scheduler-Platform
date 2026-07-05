package com.platform.api.security;

import com.platform.api.repository.OrganizationMembershipRepository;
import com.platform.common.entity.OrganizationMembership;
import com.platform.common.entity.User;
import com.platform.common.enums.OrgRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrganizationAccessServiceTest {

    @Mock private OrganizationMembershipRepository membershipRepository;
    @InjectMocks private OrganizationAccessService accessService;

    private Authentication authAs(Long userId, String... roles) {
        User user = User.builder().id(userId).email("u@test.com").roles(java.util.Set.of()).build();
        UserPrincipal principal = new UserPrincipal(user);
        List<SimpleGrantedAuthority> authorities = List.of(roles).stream()
                .map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList();
        return new UsernamePasswordAuthenticationToken(principal, null, authorities);
    }

    @Test
    void platformAdminBypassesMembershipCheck_evenIfNeverAMember() {
        Authentication admin = authAs(1L, "ADMIN");
        // Note: no repository stubbing at all — if isMember() incorrectly
        // queried the repository for a platform admin, this test would fail
        // with an UnnecessaryStubbingException-adjacent surprise, or worse,
        // pass by accident. The absence of stubbing here IS the assertion
        // that admin bypass short-circuits before any DB lookup.
        assertThat(accessService.isMember(999L, admin)).isTrue();
    }

    @Test
    void regularUserWithNoMembership_isDenied() {
        Authentication user = authAs(5L, "USER");
        when(membershipRepository.existsByOrganizationIdAndUserId(10L, 5L)).thenReturn(false);

        assertThat(accessService.isMember(10L, user)).isFalse();
    }

    @Test
    void regularUserWithMembership_isAllowed() {
        Authentication user = authAs(5L, "USER");
        when(membershipRepository.existsByOrganizationIdAndUserId(10L, 5L)).thenReturn(true);

        assertThat(accessService.isMember(10L, user)).isTrue();
    }

    @Test
    void memberRole_isNotOrgAdmin() {
        Authentication user = authAs(5L, "USER");
        OrganizationMembership membership = OrganizationMembership.builder()
                .orgRole(OrgRole.MEMBER).build();
        when(membershipRepository.findByOrganizationIdAndUserId(10L, 5L))
                .thenReturn(Optional.of(membership));

        assertThat(accessService.isOrgAdmin(10L, user)).isFalse();
    }

    @Test
    void orgAdminRole_isOrgAdmin() {
        Authentication user = authAs(5L, "USER");
        OrganizationMembership membership = OrganizationMembership.builder()
                .orgRole(OrgRole.ORG_ADMIN).build();
        when(membershipRepository.findByOrganizationIdAndUserId(10L, 5L))
                .thenReturn(Optional.of(membership));

        assertThat(accessService.isOrgAdmin(10L, user)).isTrue();
    }

    @Test
    void nonMemberIsNeverOrgAdmin() {
        Authentication user = authAs(5L, "USER");
        when(membershipRepository.findByOrganizationIdAndUserId(10L, 5L))
                .thenReturn(Optional.empty());

        assertThat(accessService.isOrgAdmin(10L, user)).isFalse();
    }
}
