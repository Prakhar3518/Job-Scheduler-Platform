package com.platform.api.mapper;

import com.platform.api.dto.MembershipResponse;
import com.platform.api.dto.OrganizationResponse;
import com.platform.common.entity.Organization;
import com.platform.common.entity.OrganizationMembership;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

/**
 * componentModel = "spring" registers this as a Spring bean at compile time
 * (annotation processor generates OrganizationMapperImpl) — no manual field
 * mapping code exists anywhere in this codebase for these two DTOs.
 */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface OrganizationMapper {

    @Mapping(target = "ownerId", source = "owner.id")
    OrganizationResponse toResponse(Organization organization);

    @Mapping(target = "userId", source = "user.id")
    @Mapping(target = "userEmail", source = "user.email")
    @Mapping(target = "userFullName", source = "user.fullName")
    MembershipResponse toMembershipResponse(OrganizationMembership membership);
}
