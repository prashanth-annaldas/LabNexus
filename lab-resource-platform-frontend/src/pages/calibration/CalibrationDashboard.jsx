
import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";

import {
    getCalibrationOverview,
    getCalibrationReminders
} from "../../services/calibrationApi";

export default function CalibrationDashboard() {

    const navigate = useNavigate();

    const [overview, setOverview] = useState([]);
    const [reminders, setReminders] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");

    const loadDashboard = async () => {
        try {
            setLoading(true);
            setError("");

            const [overviewResponse, reminderResponse] =
                await Promise.all([
                    getCalibrationOverview({ page: 0, size: 100 }),
                    getCalibrationReminders()
                ]);

            setOverview(overviewResponse.content || []);
            setReminders(reminderResponse || []);

        } catch (err) {
            console.error(err);
            setError(
                err.response?.data?.message ||
                "Unable to load calibration dashboard."
            );
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        loadDashboard();
    }, []);

    const validCount = overview.filter(
        item => item.calibrationState === "VALID"
    ).length;

    const dueSoonCount = overview.filter(
        item => item.calibrationState === "DUE_SOON"
    ).length;

    const expiredCount = overview.filter(
        item => item.calibrationState === "EXPIRED"
    ).length;

    const noCalibrationCount = overview.filter(
        item => item.calibrationState === "NONE"
    ).length;

    const statistics = [
        {
            title: "Total Equipment",
            value: overview.length,
            icon: "🔬"
        },
        {
            title: "Valid Calibration",
            value: validCount,
            icon: "✅"
        },
        {
            title: "Due Soon",
            value: dueSoonCount,
            icon: "⏰"
        },
        {
            title: "Expired",
            value: expiredCount,
            icon: "⚠️"
        },
        {
            title: "Not Calibrated",
            value: noCalibrationCount,
            icon: "📋"
        }
    ];

    if (loading) {
        return (
            <div className="calibration-page">
                Loading calibration dashboard...
            </div>
        );
    }

    return (
        <div className="calibration-page">

            <div className="calibration-header">

                <div>
                    <h1>Calibration Dashboard</h1>

                    <p>
                        Monitor equipment calibration,
                        validity and upcoming renewals.
                    </p>
                </div>

                <button
                    className="calibration-primary-btn"
                    onClick={loadDashboard}
                >
                    Refresh Dashboard
                </button>

            </div>

            {error && (
                <div className="calibration-error">
                    {error}
                </div>
            )}

            {!error && (
                <>

                    <div className="calibration-stat-grid">

                        {statistics.map(item => (
                            <div
                                className="calibration-stat-card"
                                key={item.title}
                            >
                                <div className="calibration-stat-top">
                                    <span>{item.title}</span>
                                    <span>{item.icon}</span>
                                </div>

                                <h2>{item.value}</h2>
                            </div>
                        ))}

                    </div>

                    <div className="calibration-actions">

                        <h2>Quick Actions</h2>

                        <div className="calibration-action-grid">

                            <button
                                onClick={() =>
                                    navigate(
                                        "/dashboard/calibration/records"
                                    )
                                }
                            >
                                <span>📋</span>
                                <h3>Calibration Records</h3>
                                <p>
                                    View equipment calibration
                                    history and add records.
                                </p>
                            </button>

                            <button
                                onClick={() =>
                                    navigate(
                                        "/dashboard/calibration/tasks"
                                    )
                                }
                            >
                                <span>🧑‍🔧</span>
                                <h3>Technician Tasks</h3>
                                <p>
                                    View assigned technician tasks
                                    and workload.
                                </p>
                            </button>

                        </div>

                    </div>

                    <div className="calibration-table-card">

                        <div className="calibration-section-header">
                            <div>
                                <h2>Upcoming Calibration Reminders</h2>
                                <p>
                                    Equipment requiring calibration
                                    attention.
                                </p>
                            </div>
                        </div>

                        {reminders.length === 0 ? (

                            <div className="calibration-empty">
                                No calibration reminders currently.
                            </div>

                        ) : (

                            <div className="calibration-table-wrapper">

                                <table className="calibration-table">

                                    <thead>
                                    <tr>
                                        <th>Equipment</th>
                                        <th>Asset Tag</th>
                                        <th>Next Due Date</th>
                                        <th>Days Until Due</th>
                                        <th>Status</th>
                                        <th>Message</th>
                                    </tr>
                                    </thead>

                                    <tbody>

                                    {reminders.map(item => (

                                        <tr key={item.equipmentId}>

                                            <td>
                                                {item.equipmentName}
                                            </td>

                                            <td>
                                                {item.assetTag || "-"}
                                            </td>

                                            <td>
                                                {item.nextDueDate || "-"}
                                            </td>

                                            <td>
                                                {item.daysUntilDue ?? "-"}
                                            </td>

                                            <td>
                                                    <span className={`calibration-status ${item.calibrationState?.toLowerCase()}`}>
                                                        {item.calibrationState}
                                                    </span>
                                            </td>

                                            <td>
                                                {item.message || "-"}
                                            </td>

                                        </tr>

                                    ))}

                                    </tbody>

                                </table>

                            </div>

                        )}

                    </div>

                </>
            )}

        </div>
    );
}
