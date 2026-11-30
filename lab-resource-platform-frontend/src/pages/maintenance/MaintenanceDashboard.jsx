
import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { getWorkOrders } from "../../services/maintenanceApi";

export default function MaintenanceDashboard() {
    const navigate = useNavigate();

    const [workOrders, setWorkOrders] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");

    const loadDashboard = async () => {
        try {
            setLoading(true);
            setError("");

            const response = await getWorkOrders({ page: 0, size: 100 });

            setWorkOrders(
                Array.isArray(response)
                    ? response
                    : response.content || []
            );
        } catch (err) {
            setError(
                err.response?.data?.message ||
                "Unable to load maintenance information."
            );
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        loadDashboard();
    }, []);

    const countStatus = (status) =>
        workOrders.filter(order => order.status === status).length;

    const statistics = [
        {
            title: "Total Work Orders",
            value: workOrders.length,
            color: "blue",
            icon: "📋"
        },
        {
            title: "Open",
            value: countStatus("OPEN"),
            color: "orange",
            icon: "📂"
        },
        {
            title: "Assigned",
            value: countStatus("ASSIGNED"),
            color: "purple",
            icon: "👨‍🔧"
        },
        {
            title: "In Progress",
            value: countStatus("IN_PROGRESS"),
            color: "yellow",
            icon: "⚙️"
        },
        {
            title: "Completed",
            value: countStatus("COMPLETED"),
            color: "green",
            icon: "✅"
        }
    ];

    if (loading) {
        return (
            <div className="maintenance-page">
                Loading maintenance dashboard...
            </div>
        );
    }

    return (
        <div className="maintenance-page">

            <div className="maintenance-page-header">
                <div>
                    <h1>Maintenance Dashboard</h1>
                    <p>
                        Monitor equipment maintenance and service activities.
                    </p>
                </div>

                <button
                    className="maintenance-primary-btn"
                    onClick={loadDashboard}
                >
                    Refresh Dashboard
                </button>
            </div>

            {error && (
                <div className="maintenance-error">
                    {error}
                    <button onClick={loadDashboard}>Retry</button>
                </div>
            )}

            {!error && (
                <>
                    <div className="maintenance-dashboard-stats">

                        {statistics.map((item) => (
                            <div
                                className="maintenance-dashboard-stat-card"
                                key={item.title}
                            >
                                <div className="maintenance-dashboard-stat-top">
                                    <span>{item.title}</span>
                                    <span className="maintenance-dashboard-icon">
                                        {item.icon}
                                    </span>
                                </div>

                                <h2>{item.value}</h2>
                            </div>
                        ))}

                    </div>

                    <div className="maintenance-quick-actions">

                        <h2>Quick Actions</h2>

                        <div className="maintenance-action-grid">

                            <button
                                className="maintenance-action-card"
                                onClick={() =>
                                    navigate("/dashboard/maintenance/work-orders")
                                }
                            >
                                <span>📋</span>
                                <h3>View Work Orders</h3>
                                <p>View and manage all maintenance work orders.</p>
                            </button>

                            <button
                                className="maintenance-action-card"
                                onClick={() =>
                                    navigate("/dashboard/maintenance/work-orders/new")
                                }
                            >
                                <span>➕</span>
                                <h3>Create Work Order</h3>
                                <p>Create a new equipment maintenance task.</p>
                            </button>

                            <button
                                className="maintenance-action-card"
                                onClick={() =>
                                    navigate("/dashboard/maintenance/requests")
                                }
                            >
                                <span>🔧</span>
                                <h3>Maintenance Requests</h3>
                                <p>Review and track equipment maintenance requests.</p>
                            </button>

                        </div>
                    </div>

                    <div className="maintenance-table-card">

                        <div className="maintenance-section-header">
                            <div>
                                <h2>Recent Work Orders</h2>
                                <p>Latest maintenance activities.</p>
                            </div>

                            <button
                                className="maintenance-refresh-btn"
                                onClick={() =>
                                    navigate("/dashboard/maintenance/work-orders")
                                }
                            >
                                View All
                            </button>
                        </div>

                        {workOrders.length === 0 ? (
                            <div className="maintenance-empty">
                                <h3>No Work Orders Yet</h3>
                                <p>
                                    Create a work order to begin managing
                                    equipment maintenance.
                                </p>
                            </div>
                        ) : (
                            <div className="maintenance-table-wrapper">
                                <table className="maintenance-table">
                                    <thead>
                                    <tr>
                                        <th>Work Order</th>
                                        <th>Equipment</th>
                                        <th>Priority</th>
                                        <th>Status</th>
                                        <th>Action</th>
                                    </tr>
                                    </thead>

                                    <tbody>
                                    {[...workOrders]
                                        .sort((a, b) =>
                                            new Date(b.createdAt || 0) -
                                            new Date(a.createdAt || 0)
                                        )
                                        .slice(0, 5)
                                        .map(order => (
                                            <tr key={order.id}>
                                                <td>
                                                    <strong>
                                                        {order.workOrderNumber}
                                                    </strong>
                                                    <br />
                                                    {order.title}
                                                </td>

                                                <td>
                                                    {order.equipmentName || "N/A"}
                                                </td>

                                                <td>
                                                    {order.priority}
                                                </td>

                                                <td>
                                                        <span>
                                                            {(order.status || "")
                                                                .replaceAll("_", " ")}
                                                        </span>
                                                </td>

                                                <td>
                                                    <button
                                                        className="maintenance-refresh-btn"
                                                        onClick={() =>
                                                            navigate(
                                                                `/dashboard/maintenance/work-orders/${order.id}`
                                                            )
                                                        }
                                                    >
                                                        View
                                                    </button>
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
