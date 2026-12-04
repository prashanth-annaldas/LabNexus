
import { useEffect, useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import {
    getWorkOrderById,
    startWorkOrder,
    completeWorkOrder,
    addServiceLog,
    getEligibleTechnicians,
    assignTechnician
} from "../../services/maintenanceApi";

export default function WorkOrderDetails() {
    const { id } = useParams();
    const navigate = useNavigate();

    const [order, setOrder] = useState(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [saving, setSaving] = useState(false);
    const [notes, setNotes] = useState("");
    const [resolution, setResolution] = useState("");

    const [technicians, setTechnicians] = useState([]);
    const [selectedTechnician, setSelectedTechnician] = useState("");
    const [assignmentNotes, setAssignmentNotes] = useState("");
    const [technicianError, setTechnicianError] = useState("");



    const loadOrder = async () => {
        try {
            setLoading(true);
            setError("");
            const data = await getWorkOrderById(id);
            setOrder(data);
            setResolution(data.resolutionNotes || "");
        } catch (err) {
            setError(
                err.response?.data?.message ||
                "Unable to load work order."
            );
        } finally {
            setLoading(false);
        }
    };

    const loadTechnicians = async () => {
        try {
            setTechnicianError("");

            const data = await getEligibleTechnicians(id);
            setTechnicians(data);

            if (order?.assignedTechnicianId) {
                setSelectedTechnician(String(order.assignedTechnicianId));
            }
        } catch (err) {
            setTechnicianError(
                err.response?.data?.message ||
                "Unable to load eligible technicians."
            );
        }
    };

    useEffect(() => {
        loadOrder();
        loadTechnicians();
    }, [id]);

    const handleStart = async () => {
        if (!window.confirm("Start this maintenance work?")) return;

        try {
            setSaving(true);
            await startWorkOrder(id);
            await loadOrder();
            alert("Maintenance started successfully.");
        } catch (err) {
            alert(err.response?.data?.message || "Unable to start work.");
        } finally {
            setSaving(false);
        }
    };

    const handleComplete = async (e) => {
        e.preventDefault();

        try {
            setSaving(true);
            await completeWorkOrder(id, {
                resolutionNotes: resolution
            });
            await loadOrder();
            alert("Work order completed successfully.");
        } catch (err) {
            alert(err.response?.data?.message || "Unable to complete work.");
        } finally {
            setSaving(false);
        }
    };

    const handleAddLog = async (e) => {
        e.preventDefault();

        if (!notes.trim()) return;

        try {
            setSaving(true);
            await addServiceLog(id, notes);
            setNotes("");
            await loadOrder();
            alert("Service log added successfully.");
        } catch (err) {
            alert(err.response?.data?.message || "Unable to add service log.");
        } finally {
            setSaving(false);
        }
    };


    const handleAssignTechnician = async (e) => {
        e.preventDefault();

        if (!selectedTechnician) {
            alert("Please select a technician.");
            return;
        }

        try {
            setSaving(true);

            await assignTechnician(
                id,
                Number(selectedTechnician),
                assignmentNotes
            );

            setAssignmentNotes("");

            await loadOrder();
            await loadTechnicians();

            alert("Technician assigned successfully.");
        } catch (err) {
            alert(
                err.response?.data?.message ||
                "Unable to assign technician."
            );
        } finally {
            setSaving(false);
        }
    };


    if (loading) return <p>Loading work order...</p>;
    if (error) return <p className="maintenance-error">{error}</p>;
    if (!order) return <p>Work order not found.</p>;

    return (
        <div className="maintenance-page">
            <div className="maintenance-page-header">
                <div>
                    <h1>Work Order Details</h1>
                    <p>{order.workOrderNumber}</p>
                </div>

                <button
                    className="maintenance-refresh-btn"
                    onClick={() =>
                        navigate("/dashboard/maintenance/work-orders")
                    }
                >
                    Back to Work Orders
                </button>
            </div>

            <div className="maintenance-detail-card">
                <h2>{order.title}</h2>

                <p>{order.description || "No description provided."}</p>

                <hr />

                <h3>Equipment Information</h3>
                <p><strong>Equipment:</strong> {order.equipmentName}</p>
                <p><strong>Asset Tag:</strong> {order.assetTag || "N/A"}</p>

                <hr />

                <h3>Work Order Information</h3>
                <p><strong>Type:</strong> {order.type}</p>
                <p><strong>Status:</strong> {order.status}</p>
                <p><strong>Priority:</strong> {order.priority}</p>
                <p><strong>Expected Start:</strong> {order.expectedStartDate ? new Date(order.expectedStartDate).toLocaleString() : "N/A"}</p>
                <p><strong>Expected End:</strong> {order.expectedEndDate ? new Date(order.expectedEndDate).toLocaleString() : "N/A"}</p>
                <p><strong>Assigned Technician:</strong> {order.assignedTechnicianName || "Not assigned"}</p>
                <p><strong>Created By:</strong> {order.createdByName || "N/A"}</p>
                <p><strong>Estimated / Recorded Cost:</strong> ₹{order.cost ?? 0}</p>


                {["OPEN", "ASSIGNED"].includes(order.status) && (
                    <div className="maintenance-assignment-section">
                        <hr />

                        <h3>Assign Technician</h3>

                        {technicianError && (
                            <p className="maintenance-error">
                                {technicianError}
                            </p>
                        )}

                        <form onSubmit={handleAssignTechnician}>
                            <label>Select Technician</label>

                            <select
                                value={selectedTechnician}
                                onChange={(e) => setSelectedTechnician(e.target.value)}
                                required
                            >
                                <option value="">Choose a technician</option>

                                {technicians.map((technician) => (
                                    <option
                                        key={technician.id}
                                        value={technician.id}
                                    >
                                        {technician.fullName} ({technician.email})
                                    </option>
                                ))}
                            </select>

                            <label>Assignment Notes</label>

                            <textarea
                                value={assignmentNotes}
                                onChange={(e) => setAssignmentNotes(e.target.value)}
                                placeholder="Enter assignment instructions (optional)..."
                            />

                            <button
                                type="submit"
                                className="maintenance-primary-btn"
                                disabled={saving || technicians.length === 0}
                            >
                                {saving ? "Assigning..." : "Assign Technician"}
                            </button>
                        </form>
                    </div>
                )}

                <hr />

                <h3>Maintenance Actions</h3>

                {["OPEN", "ASSIGNED"].includes(order.status) && (
                    <button
                        className="maintenance-primary-btn"
                        disabled={saving}
                        onClick={handleStart}
                    >
                        Start Work
                    </button>
                )}

                {order.status === "IN_PROGRESS" && (
                    <form onSubmit={handleComplete}>
                        <label>Resolution Notes</label>
                        <textarea
                            value={resolution}
                            onChange={(e) => setResolution(e.target.value)}
                            placeholder="Describe the maintenance completed..."
                            required
                        />

                        <button
                            className="maintenance-primary-btn"
                            disabled={saving}
                        >
                            Complete Work
                        </button>
                    </form>
                )}
            </div>

            <div className="maintenance-detail-card">
                <h3>Service Logs</h3>

                {order.serviceLogs?.length ? (
                    order.serviceLogs.map((log) => (
                        <div key={log.id} className="maintenance-log-item">
                            <strong>{log.action}</strong>
                            <p>{log.notes}</p>
                            <small>
                                {log.authorName || "System"} |{" "}
                                {log.timestamp
                                    ? new Date(log.timestamp).toLocaleString()
                                    : ""}
                            </small>
                        </div>
                    ))
                ) : (
                    <p>No service logs available.</p>
                )}

                {order.status !== "COMPLETED" &&
                    order.status !== "CANCELLED" && (
                        <form onSubmit={handleAddLog}>
                            <h4>Add Service Log</h4>

                            <textarea
                                value={notes}
                                onChange={(e) => setNotes(e.target.value)}
                                placeholder="Enter maintenance activity..."
                                required
                            />

                            <button
                                className="maintenance-primary-btn"
                                disabled={saving}
                            >
                                Add Log
                            </button>
                        </form>
                    )}
            </div>
        </div>
    );
}
