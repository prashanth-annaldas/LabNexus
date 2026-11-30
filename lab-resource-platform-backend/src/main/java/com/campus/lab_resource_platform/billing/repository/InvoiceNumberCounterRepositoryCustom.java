package com.campus.lab_resource_platform.billing.repository;

public interface InvoiceNumberCounterRepositoryCustom {

    Long getNextNumber(Integer year);
}