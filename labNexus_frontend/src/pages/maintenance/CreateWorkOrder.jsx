
import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
    getMaintenanceEquipment,
    createWorkOrder
} from "../../services/maintenanceApi";

export default function CreateWorkOrder() {
    const navigate = useNavigate();

    const [equipment, setEquipment] = useState([]);
    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState("");
    const [success, setSuccess] = useState("");

    const [form, setForm] = useState({
        equipmentId: "",
        type: "CORRECTIVE",
        title: "",
        description: "",
        priority: "MEDIUM",
        expectedStartDate: "",
        expectedEndDate: "",
        estimatedCost: ""
    });

    useEffect(() => {
        async function loadEquipment() {
            try {
                const data = await getMaintenanceEquipment();
                setEquipment(data.filter(item => item.active !== false));
            } catch (err) {
                setError(
                    err.response?.data?.message ||
                    "Unable to load equipment."
                );
            } finally {
                setLoading(false);
            }
        }

        loadEquipment();
    }, []);

    function handleChange(e) {
        const { name, value } = e.target;

        setForm(previous => ({
            ...previous,
            [name]: value
        }));
    }

    async function handleSubmit(e) {
        e.preventDefault();
        setError("");
        setSuccess("");

        if (!form.equipmentId) {
            setError("Please select equipment.");
            return;
        }

        if (
            form.expectedStartDate &&
            form.expectedEndDate &&
            new Date(form.expectedEndDate) <=
            new Date(form.expectedStartDate)
        ) {
            setError("Expected end date must be after the start date.");
            return;
        }

        if (
            form.estimatedCost !== "" &&
            Number(form.estimatedCost) < 0
        ) {
            setError("Estimated cost cannot be negative.");
            return;
        }

        const payload = {
            equipmentId: Number(form.equipmentId),
            type: form.type,
            title: form.title.trim(),
            description: form.description.trim(),
            priority: form.priority,
            expectedStartDate: form.expectedStartDate
                ? new Date(form.expectedStartDate).toISOString()
                : null,
            expectedEndDate: form.expectedEndDate
                ? new Date(form.expectedEndDate).toISOString()
                : null,
            estimatedCost: form.estimatedCost === ""
                ? null
                : Number(form.estimatedCost)
        };

        try {
            setSaving(true);

            const created = await createWorkOrder(payload);

            setSuccess(
                `Work order ${created.workOrderNumber} created successfully.`
            );
        } catch (err) {
            setError(
                err.response?.data?.message ||
                "Failed to create work order. Please try again."
            );
        } finally {
            setSaving(false);
        }
    }

    if (loading) {
        return <div className="maintenance-form-page">Loading equipment...</div>;
    }

    return (
        <div className="maintenance-form-page">
            <div className="maintenance-form-header">
                <div>
                    <h1>Create Work Order</h1>
                    <p>Create a maintenance task for laboratory equipment.</p>
                </div>

                <button
                    type="button"
                    className="maintenance-secondary-btn"
                    onClick={() => navigate("/dashboard/maintenance/work-orders")}
                >
                    Back to Work Orders
                </button>
            </div>

            {error && (
                <div className="maintenance-error">{error}</div>
            )}

            {success && (
                <div className="maintenance-success">
                    {success}
                    <button
                        type="button"
                        onClick={() => navigate("/dashboard/maintenance/work-orders")}
                    >
                        View Work Orders
                    </button>
                </div>
            )}

            {!success && (
                <form
                    className="maintenance-form-card"
                    onSubmit={handleSubmit}
                >
                    <div className="maintenance-form-grid">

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
                                        {item.name} ({item.assetTag})
                                    </option>
                                ))}
                            </select>

                            {equipment.length === 0 && (
                                <small>
                                    No active equipment found. Register equipment first.
                                </small>
                            )}
                        </div>

                        <div className="maintenance-field">
                            <label>Work Order Type *</label>
                            <select
                                name="type"
                                value={form.type}
                                onChange={handleChange}
                                required
                            >
                                <option value="PREVENTIVE">Preventive</option>
                                <option value="CORRECTIVE">Corrective</option>
                                <option value="CALIBRATION">Calibration</option>
                            </select>
                        </div>

                        <div className="maintenance-field full-width">
                            <label>Work Order Title *</label>
                            <input
                                type="text"
                                name="title"
                                value={form.title}
                                onChange={handleChange}
                                placeholder="Enter work order title"
                                maxLength={200}
                                required
                            />
                        </div>

                        <div className="maintenance-field full-width">
                            <label>Description</label>
                            <textarea
                                name="description"
                                value={form.description}
                                onChange={handleChange}
                                placeholder="Describe the maintenance work..."
                                maxLength={2000}
                                rows={4}
                            />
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

                        <div className="maintenance-field">
                            <label>Estimated Cost (₹)</label>
                            <input
                                type="number"
                                name="estimatedCost"
                                value={form.estimatedCost}
                                onChange={handleChange}
                                min="0"
                                step="0.01"
                                placeholder="Enter estimated cost"
                            />
                        </div>

                        <div className="maintenance-field">
                            <label>Expected Start Date</label>
                            <input
                                type="datetime-local"
                                name="expectedStartDate"
                                value={form.expectedStartDate}
                                onChange={handleChange}
                            />
                        </div>

                        <div className="maintenance-field">
                            <label>Expected End Date</label>
                            <input
                                type="datetime-local"
                                name="expectedEndDate"
                                value={form.expectedEndDate}
                                onChange={handleChange}
                            />
                        </div>

                    </div>

                    <div className="maintenance-form-actions">
                        <button
                            type="button"
                            className="maintenance-secondary-btn"
                            onClick={() => navigate("/dashboard/maintenance/work-orders")}
                        >
                            Cancel
                        </button>

                        <button
                            type="submit"
                            className="maintenance-primary-btn"
                            disabled={saving || equipment.length === 0}
                        >
                            {saving ? "Creating..." : "Create Work Order"}
                        </button>
                    </div>
                </form>
            )}
        </div>
    );
}
