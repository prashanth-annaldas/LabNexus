
import { useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import api from "../../services/api";

export default function WorkOrders() {
    const navigate = useNavigate();

    const [workOrders, setWorkOrders] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");

    const [search, setSearch] = useState("");
    const [statusFilter, setStatusFilter] = useState("ALL");
    const [priorityFilter, setPriorityFilter] = useState("ALL");

    const [page, setPage] = useState(0);
    const [totalPages, setTotalPages] = useState(0);

    const fetchWorkOrders = async () => {
        try {
            setLoading(true);
            setError("");

            const response = await api.get(
                "/api/maintenance/work-orders",
                {
                    params: {
                        page,
                        size: 50,
                        status: statusFilter === "ALL"
                            ? undefined
                            : statusFilter,
                    },
                }
            );

            const result = response.data;

            setWorkOrders(
                Array.isArray(result)
                    ? result
                    : result.content || []
            );

            setTotalPages(result.totalPages || 0);
        } catch (err) {
            console.error("Failed to load work orders:", err);

            setError(
                err.response?.data?.message ||
                "Unable to load work orders. Please try again."
            );
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        fetchWorkOrders();
    }, [page, statusFilter]);

    const filteredOrders = useMemo(() => {
        return workOrders.filter((order) => {
            const keyword = search.toLowerCase();

            const matchesSearch =
                (order.workOrderNumber || "").toLowerCase().includes(keyword) ||
                (order.title || "").toLowerCase().includes(keyword) ||
                (order.equipmentName || "").toLowerCase().includes(keyword) ||
                (order.assignedTechnicianName || "").toLowerCase().includes(keyword);

            const matchesPriority =
                priorityFilter === "ALL" ||
                order.priority === priorityFilter;

            return matchesSearch && matchesPriority;
        });
    }, [workOrders, search, priorityFilter]);

    const formatDate = (date) => {
        if (!date) return "Not scheduled";

        return new Date(date).toLocaleDateString("en-IN", {
            day: "2-digit",
            month: "short",
            year: "numeric",
        });
    };

    const formatStatus = (status) => {
        return (status || "UNKNOWN")
            .replaceAll("_", " ");
    };

    const getStatusClass = (status) => {
        switch (status) {
            case "OPEN":
                return "maintenance-status-open";
            case "ASSIGNED":
                return "maintenance-status-assigned";
            case "IN_PROGRESS":
                return "maintenance-status-progress";
            case "COMPLETED":
                return "maintenance-status-completed";
            case "CANCELLED":
                return "maintenance-status-cancelled";
            default:
                return "";
        }
    };

    const getPriorityClass = (priority) => {
        switch (priority) {
            case "LOW":
                return "maintenance-priority-low";
            case "MEDIUM":
                return "maintenance-priority-medium";
            case "HIGH":
                return "maintenance-priority-high";
            case "CRITICAL":
                return "maintenance-priority-critical";
            default:
                return "";
        }
    };

    return (
        <div className="maintenance-page">

            <div className="maintenance-page-header">
                <div>
                    <h1>Work Orders</h1>
                    <p>
                        Manage equipment maintenance and service activities.
                    </p>
                </div>

                <button
                    className="maintenance-primary-btn"
                    onClick={() => navigate("/dashboard/maintenance/work-orders/new")}
                >
                    + Create Work Order
                </button>
            </div>

            <div className="maintenance-stats">
                <div className="maintenance-stat-card">
                    <span>Total Work Orders</span>
                    <h2>{workOrders.length}</h2>
                </div>

                <div className="maintenance-stat-card">
                    <span>Open</span>
                    <h2>
                        {workOrders.filter(
                            (order) => order.status === "OPEN"
                        ).length}
                    </h2>
                </div>

                <div className="maintenance-stat-card">
                    <span>In Progress</span>
                    <h2>
                        {workOrders.filter(
                            (order) => order.status === "IN_PROGRESS"
                        ).length}
                    </h2>
                </div>

                <div className="maintenance-stat-card">
                    <span>Completed</span>
                    <h2>
                        {workOrders.filter(
                            (order) => order.status === "COMPLETED"
                        ).length}
                    </h2>
                </div>
            </div>

            <div className="maintenance-table-card">

                <div className="maintenance-filter-bar">

                    <input
                        type="text"
                        placeholder="Search work orders..."
                        value={search}
                        onChange={(e) => setSearch(e.target.value)}
                    />

                    <select
                        value={statusFilter}
                        onChange={(e) => {
                            setStatusFilter(e.target.value);
                            setPage(0);
                        }}
                    >
                        <option value="ALL">All Statuses</option>
                        <option value="OPEN">Open</option>
                        <option value="ASSIGNED">Assigned</option>
                        <option value="IN_PROGRESS">In Progress</option>
                        <option value="COMPLETED">Completed</option>
                        <option value="CANCELLED">Cancelled</option>
                    </select>

                    <select
                        value={priorityFilter}
                        onChange={(e) => setPriorityFilter(e.target.value)}
                    >
                        <option value="ALL">All Priorities</option>
                        <option value="LOW">Low</option>
                        <option value="MEDIUM">Medium</option>
                        <option value="HIGH">High</option>
                        <option value="CRITICAL">Critical</option>
                    </select>

                    <button
                        className="maintenance-refresh-btn"
                        onClick={fetchWorkOrders}
                    >
                        Refresh
                    </button>
                </div>

                {loading ? (
                    <div className="maintenance-message">
                        Loading work orders...
                    </div>
                ) : error ? (
                    <div className="maintenance-error">
                        {error}
                        <button onClick={fetchWorkOrders}>
                            Retry
                        </button>
                    </div>
                ) : filteredOrders.length === 0 ? (
                    <div className="maintenance-empty">
                        <h3>No work orders found</h3>
                        <p>
                            There are no work orders matching your filters.
                        </p>
                    </div>
                ) : (
                    <div className="maintenance-table-wrapper">
                        <table className="maintenance-table">
                            <thead>
                            <tr>
                                <th>Work Order</th>
                                <th>Equipment</th>
                                <th>Technician</th>
                                <th>Priority</th>
                                <th>Status</th>
                                <th>Expected Completion</th>
                                <th>Action</th>
                            </tr>
                            </thead>

                            <tbody>
                            {filteredOrders.map((order) => (
                                <tr key={order.id}>
                                    <td>
                                        <strong>
                                            {order.workOrderNumber || `WO-${order.id}`}
                                        </strong>
                                        <small>{order.title}</small>
                                    </td>

                                    <td>
                                        {order.equipmentName || "N/A"}
                                        <small>{order.assetTag || ""}</small>
                                    </td>

                                    <td>
                                        {order.assignedTechnicianName || "Unassigned"}
                                    </td>

                                    <td>
                                            <span className={`maintenance-priority ${getPriorityClass(order.priority)}`}>
                                                {order.priority || "N/A"}
                                            </span>
                                    </td>

                                    <td>
                                            <span className={`maintenance-status ${getStatusClass(order.status)}`}>
                                                {formatStatus(order.status)}
                                            </span>
                                    </td>

                                    <td>
                                        {formatDate(order.expectedEndDate)}
                                        {order.overdue && (
                                            <small className="maintenance-overdue">
                                                Overdue
                                            </small>
                                        )}
                                    </td>

                                    <td>
                                        <button
                                            className="maintenance-view-btn"
                                            onClick={() =>
                                                navigate(
                                                    `/dashboard/maintenance/work-orders/${order.id}`
                                                )
                                            }
                                        >
                                            View Details
                                        </button>
                                    </td>
                                </tr>
                            ))}
                            </tbody>
                        </table>
                    </div>
                )}

                {!loading && totalPages > 1 && (
                    <div className="maintenance-pagination">
                        <button
                            disabled={page === 0}
                            onClick={() => setPage((current) => current - 1)}
                        >
                            Previous
                        </button>

                        <span>
                            Page {page + 1} of {totalPages}
                        </span>

                        <button
                            disabled={page + 1 >= totalPages}
                            onClick={() => setPage((current) => current + 1)}
                        >
                            Next
                        </button>
                    </div>
                )}

            </div>
        </div>
    );
}
