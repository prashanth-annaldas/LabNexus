
import api from "./api";

// Fetch equipment available to the logged-in Lab Manager
export const getMaintenanceEquipment = async () => {
    const response = await api.get("/api/equipment");
    return Array.isArray(response.data)
        ? response.data
        : response.data.content || [];
};

// Create a new work order
export const createWorkOrder = async (workOrderData) => {
    const response = await api.post(
        "/api/maintenance/work-orders",
        workOrderData
    );
    return response.data;
};

// Fetch all work orders
export const getWorkOrders = async (params = {}) => {
    const response = await api.get(
        "/api/maintenance/work-orders",
        { params }
    );
    return response.data;
};

// Fetch one work order
export const getWorkOrderById = async (id) => {
    const response = await api.get(
        `/api/maintenance/work-orders/${id}`
    );
    return response.data;
};


export const startWorkOrder = async (id) => {
    const response = await api.post(
        `/api/maintenance/work-orders/${id}/start`
    );
    return response.data;
};

export const completeWorkOrder = async (id, data) => {
    const response = await api.post(
        `/api/maintenance/work-orders/${id}/complete`,
        data
    );
    return response.data;
};

export const addServiceLog = async (id, note) => {
    const response = await api.post(
        `/api/maintenance/work-orders/${id}/logs`,
        { note }
    );
    return response.data;
};


export const getEligibleTechnicians = async (workOrderId) => {
    const response = await api.get(
        `/api/maintenance/work-orders/${workOrderId}/eligible-technicians`
    );
    return response.data;
};

export const assignTechnician = async (
    workOrderId,
    technicianId,
    notes = ""
) => {
    const response = await api.post(
        `/api/maintenance/work-orders/${workOrderId}/assign`,
        {
            technicianId,
            notes
        }
    );
    return response.data;
};
