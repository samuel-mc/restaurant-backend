package com.platolisto.restaurant_backend.service;

import com.platolisto.restaurant_backend.dto.PublicStaffMemberResponse;
import com.platolisto.restaurant_backend.entity.StaffMember;
import com.platolisto.restaurant_backend.multitenancy.TenantContext;
import com.platolisto.restaurant_backend.repository.StaffMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PublicStaffService {

    private final StaffMemberRepository staffMemberRepository;

    @Transactional(readOnly = true)
    public List<PublicStaffMemberResponse> listActiveStaff() {
        Long restaurantId = TenantContext.getCurrentTenant();
        if (restaurantId == null) {
            throw new IllegalStateException("No se pudo identificar el restaurante en el contexto actual.");
        }

        return staffMemberRepository.findByRestaurantIdAndActiveTrue(restaurantId).stream()
                .sorted(Comparator.comparing(StaffMember::getName, String.CASE_INSENSITIVE_ORDER))
                .map(member -> PublicStaffMemberResponse.builder()
                        .id(member.getId())
                        .name(member.getName())
                        .role(member.getRole())
                        .build())
                .toList();
    }
}
