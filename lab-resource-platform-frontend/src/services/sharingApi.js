
import api from "./api";

// ==========================================
// SHARED EQUIPMENT DISCOVERY
// ==========================================

export const discoverSharedEquipment = (params = {}) => {
    return api.get("/api/sharing/discovery", {
        params: {
            page: params.page ?? 0,
            size: params.size ?? 10,
            keyword: params.keyword || undefined,
            institutionId: params.institutionId || undefined,
            categoryId: params.categoryId || undefined,
        },
    });
};

// ==========================================
// SHARING LISTING MANAGEMENT
// ==========================================

export const getListingById = (id) =>
    api.get(`/api/sharing/listings/${id}`);

export const getListingByEquipmentId = (equipmentId) =>
    api.get(`/api/sharing/listings/equipment/${equipmentId}`);

export const createSharingListing = (data) =>
    api.post("/api/sharing/listings", data);

export const updateSharingListing = (id, data) =>
    api.put(`/api/sharing/listings/${id}`, data);

export const activateSharingListing = (id) =>
    api.patch(`/api/sharing/listings/${id}/activate`);

export const deactivateSharingListing = (id) =>
    api.patch(`/api/sharing/listings/${id}/deactivate`);

// ==========================================
// ACCESS REQUESTS
// ==========================================

export const createAccessRequest = (data) =>
    api.post("/api/sharing/access-requests", data);

export const getMyAccessRequests = (params = {}) =>
    api.get("/api/sharing/access-requests/my", { params });

export const getDepartmentAccessRequests = (params = {}) =>
    api.get("/api/sharing/access-requests/department", { params });

export const getRequestingInstitutionRequests = (params = {}) =>
    api.get("/api/sharing/access-requests/requesting-institution", { params });

export const getOwnerInstitutionRequests = (params = {}) =>
    api.get("/api/sharing/access-requests/owner-institution", { params });

export const getAccessRequestById = (id) =>
    api.get(`/api/sharing/access-requests/${id}`);

export const forwardAccessRequest = (id, remarks = "") =>
    api.post(`/api/sharing/access-requests/${id}/forward`, { remarks });

export const rejectRequestingInstitutionRequest = (id, remarks) =>
    api.post(`/api/sharing/access-requests/${id}/reject-requesting`, {
        remarks,
    });

export const approveAccessRequest = (id, remarks = "") =>
    api.post(`/api/sharing/access-requests/${id}/approve`, { remarks });

export const rejectOwnerInstitutionRequest = (id, remarks) =>
    api.post(`/api/sharing/access-requests/${id}/reject-owner`, {
        remarks,
    });

export const withdrawAccessRequest = (id) =>
    api.post(`/api/sharing/access-requests/${id}/withdraw`);

// ==========================================
// SHARING AGREEMENTS
// ==========================================

export const getSharingAgreements = (params = {}) =>
    api.get("/api/sharing/agreements", { params });

export const getSharingAgreementById = (id) =>
    api.get(`/api/sharing/agreements/${id}`);

export const getAgreementGrants = (agreementId) =>
    api.get(`/api/sharing/agreements/${agreementId}/grants`);

export const revokeSharingAgreement = (id, reason) =>
    api.post(`/api/sharing/agreements/${id}/revoke`, { reason });

export const revokeAccessGrant = (id, reason) =>
    api.post(`/api/sharing/grants/${id}/revoke`, { reason });

// ==========================================
// USAGE FEES
// ==========================================

export const getAgreementUsageFees = (
    agreementId,
    startDate,
    endDate
) =>
    api.get(`/api/sharing/agreements/${agreementId}/usage-fees`, {
        params: {
            startDate: startDate || undefined,
            endDate: endDate || undefined,
        },
    });

// ==========================================
// SHARED EQUIPMENT SCHEDULE
// ==========================================

export const getSharedEquipmentSchedule = (
    equipmentId,
    startDate,
    endDate
) =>
    api.get(`/api/sharing/equipment/${equipmentId}/shared-schedule`, {
        params: {
            startDate: startDate || undefined,
            endDate: endDate || undefined,
        },
    });
