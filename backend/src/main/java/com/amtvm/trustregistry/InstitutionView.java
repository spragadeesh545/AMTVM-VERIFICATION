package com.amtvm.trustregistry;

import com.amtvm.institution.Institution;

/** An institution option for the trusted-record form. */
public record InstitutionView(Long id,
                              String code,
                              String name,
                              String type,
                              String city,
                              String state,
                              String verificationChannel) {

    public static InstitutionView from(Institution institution) {
        return new InstitutionView(
                institution.getId(),
                institution.getCode(),
                institution.getName(),
                institution.getType(),
                institution.getCity(),
                institution.getState(),
                institution.getVerificationChannel().name());
    }
}
