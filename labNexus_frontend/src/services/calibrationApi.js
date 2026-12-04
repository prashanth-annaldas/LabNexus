
import api from "./api";

// Equipment list
export const getCalibrationEquipment = async () => {
    const response = await api.get("/api/equipment");
    return response.data;
};

// Calibration overview
export const getCalibrationOverview = async (params = {}) => {
    const response = await api.get(
        "/api/calibration/overview",
        { params }
    );
    return response.data;
};

// Calibration reminders
export const getCalibrationReminders = async () => {
    const response = await api.get(
        "/api/calibration/reminders"
    );
    return response.data;
};

// Get records for one equipment
export const getCalibrationRecords = async (equipmentId) => {
    const response = await api.get(
        `/api/equipment/${equipmentId}/calibrations`
    );
    return response.data;
};

// Create calibration record
export const createCalibrationRecord = async (equipmentId, data) => {
    const response = await api.post(
        `/api/equipment/${equipmentId}/calibrations`,
        data
    );
    return response.data;
};

// Technician's assigned tasks
export const getMyTechnicianTasks = async (params = {}) => {
    const response = await api.get(
        "/api/technician/tasks/my",
        { params }
    );
    return response.data;
};

// Technician workload
export const getTechnicianWorkload = async () => {
    const response = await api.get(
        "/api/technician/workload"
    );
    return response.data;
};
