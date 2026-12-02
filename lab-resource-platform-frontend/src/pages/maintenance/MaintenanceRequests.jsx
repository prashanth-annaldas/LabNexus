import { useEffect, useState } from "react";
import { useAuth } from "../../context/AuthContext";
import {
    getMaintenanceEquipment,
    submitMaintenanceRequest,
    getMyMaintenanceRequests,
    getMaintenanceRequestQueue,
    approveMaintenanceRequest,
    rejectMaintenanceRequest
} from "../../services/maintenanceApi";

export default function MaintenanceRequests() {
    const { user } = useAuth();

    const isLabManager = user?.role === "LAB_MANAGER";
    const canViewQueue =
        isLabManager || user?.role === "INSTITUTION_ADMINISTRATOR";

    const [equipment, setEquipment] = useState([]);
    const [requests, setRequests] = useState([]);

    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState("");
    const [success, setSuccess] = useState("");

    const [form, setForm] = useState({
        equipmentId: "",
        title: "",
        description: "",
        priority: "MEDIUM"
    });

    const loadData = async () => {
        try {
            setLoading(true);
            setError("");

            const equipmentData = await getMaintenanceEquipment();
            setEquipment(equipmentData.filter(item => item.active !== false));

            const response = canViewQueue
                ? await getMaintenanceRequestQueue({ page: 0, size: 100 })
                : await getMyMaintenanceRequests({ page: 0, size: 100 });

            setRequests(
                Array.isArray(response)
                    ? response
                    : response.content || []
            );
        } catch (err) {
            setError(
                err.response?.data?.message ||
                "Unable to load maintenance requests."
            );
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        loadData();
    }, [user?.role]);

    const handleChange = (e) => {
        const { name, value } = e.target;

        setForm(previous => ({
            ...previous,
            [name]: value
        }));
    };

    const handleSubmit = async (e) => {
        e.preventDefault();

        setError("");
        setSuccess("");

        if (!form.equipmentId) {
            setError("Please select equipment.");
            return;
        }

        try {
            setSaving(true);

            await submitMaintenanceRequest({
                equipmentId: Number(form.equipmentId),
                title: form.title.trim(),
                description: form.description.trim(),
                priority: form.priority
            });

            setSuccess("Maintenance request submitted successfully.");

            setForm({
                equipmentId: "",
                title: "",
                description: "",
                priority: "MEDIUM"
            });

            await loadData();
        } catch (err) {
            setError(
                err.response?.data?.message ||
                "Unable to submit maintenance request."
            );
        } finally {
            setSaving(false);
        }
    };

    const handleReview = async (request, action) => {
        const remarks = window.prompt(
            `Enter remarks for ${action === "approve" ? "approval" : "rejection"} (optional):`
        );

        if (remarks === null) return;

        try {
            setSaving(true);
            setError("");
            setSuccess("");

            if (action === "approve") {
                await approveMaintenanceRequest(request.id, remarks);
                setSuccess(
                    "Request approved. A corrective work order has been created."
                );
            } else {
                await rejectMaintenanceRequest(request.id, remarks);
                setSuccess("Maintenance request rejected.");
            }

            await loadData();
        } catch (err) {
            setError(
                err.response?.data?.message ||
                `Unable to ${action} maintenance request.`
            );
        } finally {
            setSaving(false);
        }
    };

    const countStatus = (status) =>
        requests.filter(request => request.status === status).length;

    if (loading) {
        return (
            <div className="maintenance-page">
                Loading maintenance requests...
            </div>
        );
    }

    return (
        <div className="maintenance-page">
            <div className="maintenance-page-header">
                <div>
                    <h1>Maintenance Requests</h1>
                    <p>
                        Submit equipment maintenance issues and track their progress.
                    </p>
                </div>

                <button
                    className="maintenance-refresh-btn"
                    onClick={loadData}
                    disabled={saving}
                >
                    Refresh
                </button>
            </div>

            {error && (
                <div className="maintenance-error">
                    {error}
                </div>
            )}

            {success && (
                <div className="maintenance-success">
                    {success}
                </div>
            )}

            <div className="maintenance-dashboard-stats">
                <div className="maintenance-dashboard-stat-card">
                    <span>Total Requests</span>
                    <h2>{requests.length}</h2>
                </div>

                <div className="maintenance-dashboard-stat-card">
                    <span>Pending</span>
                    <h2>{countStatus("PENDING")}</h2>
                </div>

                <div className="maintenance-dashboard-stat-card">
                    <span>Approved</span>
                    <h2>{countStatus("APPROVED")}</h2>
                </div>

                <div className="maintenance-dashboard-stat-card">
                    <span>Rejected</span>
                    <h2>{countStatus("REJECTED")}</h2>
                </div>
            </div>

            <div className="maintenance-detail-card">
                <h2>Submit Maintenance Request</h2>
                <p>Report an equipment issue to your laboratory manager.</p>

                <form
                    className="maintenance-request-form"
                    onSubmit={handleSubmit}
                >
                    <div className="maintenance-field">
                        <label>Equipment *</label>

                        <select
                            name="equipmentId"
                            value={form.equipmentId}
                            onChange={handleChange}
                            required
                        >
                            <option value="">Select equipment</option>

                            {equipment.map(item => (
                                <option key={item.id} value={item.id}>
                                    {item.name} ({item.assetTag || "No asset tag"})
                                </option>
                            ))}
                        </select>

                        {equipment.length === 0 && (
                            <small>No active equipment is available.</small>
                        )}
                    </div>

                    <div className="maintenance-field">
                        <label>Priority *</label>

                        <select
                            name="priority"
                            value={form.priority}
                            onChange={handleChange}
                            required
                        >
                            <option value="LOW">Low</option>
                            <option value="MEDIUM">Medium</option>
                            <option value="HIGH">High</option>
                            <option value="CRITICAL">Critical</option>
                        </select>
                    </div>

                    <div className="maintenance-field full-width">
                        <label>Request Title *</label>

                        <input
                            type="text"
                            name="title"
                            value={form.title}
                            onChange={handleChange}
                            placeholder="Example: Microscope is not working"
                            maxLength={200}
                            required
                        />
                    </div>

                    <div className="maintenance-field full-width">
                        <label>Issue Description *</label>

                        <textarea
                            name="description"
                            value={form.description}
                            onChange={handleChange}
                            placeholder="Describe the equipment issue..."
                            maxLength={2000}
                            rows={5}
                            required
                        />
                    </div>

                    <button
                        type="submit"
                        className="maintenance-primary-btn"
                        disabled={saving || equipment.length === 0}
                    >
                        {saving ? "Submitting..." : "Submit Request"}
                    </button>
                </form>
            </div>

            <div className="maintenance-detail-card">
                <div className="maintenance-section-header">
                    <div>
                        <h2>
                            {canViewQueue
                                ? "Maintenance Request Queue"
                                : "My Maintenance Requests"}
                        </h2>

                        <p>
                            {canViewQueue
                                ? "Review requests submitted by users in your institution."
                                : "View the status of your submitted requests."}
                        </p>
                    </div>
                </div>

                {requests.length === 0 ? (
                    <div className="maintenance-empty">
                        <h3>No maintenance requests found</h3>
                        <p>Submitted requests will appear here.</p>
                    </div>
                ) : (
                    <div className="maintenance-table-wrapper">
                        <table className="maintenance-table">
                            <thead>
                            <tr>
                                <th>Request</th>
                                <th>Equipment</th>
                                {canViewQueue && <th>Requester</th>}
                                <th>Priority</th>
                                <th>Status</th>
                                <th>Submitted</th>
                                {canViewQueue && <th>Action</th>}
                            </tr>
                            </thead>

                            <tbody>
                            {requests.map(request => (
                                <tr key={request.id}>
                                    <td>
                                        <strong>{request.title}</strong>
                                        <small className="maintenance-request-description">
                                            {request.description}
                                        </small>
                                    </td>

                                    <td>
                                        {request.equipmentName || "N/A"}
                                        <small>
                                            {request.assetTag || ""}
                                        </small>
                                    </td>

                                    {canViewQueue && (
                                        <td>
                                            {request.requesterName || "N/A"}
                                            <small>
                                                {request.requesterEmail || ""}
                                            </small>
                                        </td>
                                    )}

                                    <td>{request.priority}</td>

                                    <td>
                                            <span className={`maintenance-status ${request.status?.toLowerCase()}`}>
                                                {request.status?.replaceAll("_", " ")}
                                            </span>
                                    </td>

                                    <td>
                                        {request.createdAt
                                            ? new Date(request.createdAt).toLocaleDateString()
                                            : "N/A"}
                                    </td>

                                    {canViewQueue && (
                                        <td>
                                            {isLabManager &&
                                            request.status === "PENDING" ? (
                                                <div className="maintenance-review-actions">
                                                    <button
                                                        type="button"
                                                        className="maintenance-approve-btn"
                                                        disabled={saving}
                                                        onClick={() =>
                                                            handleReview(request, "approve")
                                                        }
                                                    >
                                                        Approve
                                                    </button>

                                                    <button
                                                        type="button"
                                                        className="maintenance-reject-btn"
                                                        disabled={saving}
                                                        onClick={() =>
                                                            handleReview(request, "reject")
                                                        }
                                                    >
                                                        Reject
                                                    </button>
                                                </div>
                                            ) : (
                                                <span>
                                                        {request.status === "PENDING"
                                                            ? "Awaiting Lab Manager"
                                                            : "Reviewed"}
                                                    </span>
                                            )}
                                        </td>
                                    )}
                                </tr>
                            ))}
                            </tbody>
                        </table>
                    </div>
                )}
            </div>
        </div>
    );
}