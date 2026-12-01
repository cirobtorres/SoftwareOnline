package br.com.softwareonline.store.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/** notification-service -> store, after the e-mail with these keys was sent. */
public record LicensesDeliveredRequest(@NotEmpty @Size(max = 1000) List<UUID> licenseKeyIds) {}
