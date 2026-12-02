
import { useCallback, useEffect, useMemo, useState } from "react";
import { useAuth } from "../../context/AuthContext";
import {
    getMyAccessRequests,
    getDepartmentAccessRequests,
    getRequestingInstitutionRequests,
    getOwnerInstitutionRequests,
    forwardAccessRequest,
    rejectRequestingInstitutionRequest,
    approveAccessRequest,
    rejectOwnerInstitutionRequest,
    withdrawAccessRequest,
} from "../../services/sharingApi";

function AccessRequests() {
    const { user } = useAuth();

    const role = user?.role;
    const isAdmin = role === "INSTITUTION_ADMINISTRATOR";
    const isSystemAdmin = role === "SYSTEM_ADMINISTRATOR";
    const isDepartmentHead = role === "DEPARTMENT_HEAD";

    const [requests, setRequests] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [success, setSuccess] = useState("");

    const [filter, setFilter] = useState("ALL");
    const [search, setSearch] = useState("");

    const [reviewTarget, setReviewTarget] = useState(null);
    const [remarks, setRemarks] = useState("");
    const [processing, setProcessing] = useState(false);

    const loadRequests = useCallback(async () => {
        try {
            setLoading(true);
            setError("");
            setSuccess("");

            let results = [];

            if (isAdmin || isSystemAdmin) {
                const [requestingResponse, ownerResponse] =
                    await Promise.all([
                        getRequestingInstitutionRequests({
                            page: 0,
                            size: 100,
                        }),
                        getOwnerInstitutionRequests({
                            page: 0,
                            size: 100,
                        }),
                    ]);

                results = [
                    ...(requestingResponse.data?.content || []),
                    ...(ownerResponse.data?.content || []),
                ];

                // Remove duplicates if any.
                results = Array.from(
                    new Map(results.map((item) => [item.id, item])).values()
                );
            } else if (isDepartmentHead) {
                const response = await getDepartmentAccessRequests({
                    page: 0,
                    size: 100,
                });

                results = response.data?.content || [];
            } else {
                const response = await getMyAccessRequests({
                    page: 0,
                    size: 100,
                });

                results = response.data?.content || [];
            }

            setRequests(results);
        } catch (err) {
            setError(
                err.response?.data?.message ||
                err.response?.data?.detail ||
                err.response?.data?.error ||
                "Unable to load access requests."
            );
        } finally {
            setLoading(false);
        }
    }, [isAdmin, isSystemAdmin, isDepartmentHead]);

    useEffect(() => {
        loadRequests();
    }, [loadRequests]);

    const filteredRequests = useMemo(() => {
        return requests.filter((request) => {
            const keyword = search.toLowerCase();

            const matchesSearch =
                String(request.id).includes(keyword) ||
                request.equipmentName?.toLowerCase().includes(keyword) ||
                request.requesterName?.toLowerCase().includes(keyword) ||
                request.requesterEmail?.toLowerCase().includes(keyword) ||
                request.requestingInstitutionName?.toLowerCase().includes(keyword) ||
                request.ownerInstitutionName?.toLowerCase().includes(keyword);

            const matchesStatus =
                filter === "ALL" || request.status === filter;

            return matchesSearch && matchesStatus;
        });
    }, [requests, search, filter]);

    const counts = {
        total: requests.length,
        pending: requests.filter((r) => r.status === "PENDING").length,
        forwarded: requests.filter((r) => r.status === "FORWARDED").length,
        approved: requests.filter((r) => r.status === "APPROVED").length,
        rejected: requests.filter((r) => r.status === "REJECTED").length,
    };

    function canReviewAtRequestingInstitution(request) {
        if (request.status !== "PENDING") return false;

        if (isSystemAdmin) return true;

        return (
            isAdmin &&
            Number(user?.institutionId) ===
            Number(request.requestingInstitutionId)
        );
    }

    function canReviewAtOwnerInstitution(request) {
        if (request.status !== "FORWARDED") return false;

        if (isSystemAdmin) return true;

        return (
            isAdmin &&
            Number(user?.institutionId) ===
            Number(request.ownerInstitutionId)
        );
    }

    function canWithdraw(request) {
        return (
            request.status === "PENDING" &&
            Number(user?.id) === Number(request.requesterId)
        );
    }

    function openReview(request, action) {
        setReviewTarget({ request, action });
        setRemarks("");
        setError("");
        setSuccess("");
    }

    async function handleReviewSubmit() {
        if (!reviewTarget) return;

        const { request, action } = reviewTarget;

        const requiresRemarks =
            action === "REJECT_REQUESTING" ||
            action === "REJECT_OWNER";

        if (requiresRemarks && !remarks.trim()) {
            setError("Please enter remarks before rejecting a request.");
            return;
        }

        try {
            setProcessing(true);
            setError("");
            setSuccess("");

            const reviewData = { remarks: remarks.trim() };

            if (action === "FORWARD") {
                await forwardAccessRequest(request.id, remarks.trim());
                setSuccess("Request forwarded successfully.");
            }

            if (action === "REJECT_REQUESTING") {
                await rejectRequestingInstitutionRequest(
                    request.id,
                    remarks.trim()
                );
                setSuccess("Request rejected by requesting institution.");
            }

            if (action === "APPROVE") {
                await approveAccessRequest(
                    request.id,
                    remarks.trim()
                );
                setSuccess(
                    "Request approved. Sharing agreement and access grant have been created."
                );
            }

            if (action === "REJECT_OWNER") {
                await rejectOwnerInstitutionRequest(
                    request.id,
                    remarks.trim()
                );
                setSuccess("Request rejected by equipment owner institution.");
            }

            setReviewTarget(null);
            setRemarks("");

            await loadRequests();

        } catch (err) {
            setError(
                err.response?.data?.message ||
                err.response?.data?.detail ||
                err.response?.data?.error ||
                "Unable to process this request."
            );
        } finally {
            setProcessing(false);
        }
    }

    async function handleWithdraw(request) {
        const confirmed = window.confirm(
            `Are you sure you want to withdraw request #${request.id}?`
        );

        if (!confirmed) return;

        try {
            setError("");
            setSuccess("");

            await withdrawAccessRequest(request.id);

            setSuccess("Access request withdrawn successfully.");

            await loadRequests();
        } catch (err) {
            setError(
                err.response?.data?.message ||
                err.response?.data?.detail ||
                err.response?.data?.error ||
                "Unable to withdraw request."
            );
        }
    }

    function getStatusClass(status) {
        return (status || "pending").toLowerCase();
    }

    function formatDate(date) {
        if (!date) return "—";

        return new Date(`${date}T00:00:00`).toLocaleDateString(
            "en-IN",
            {
                day: "2-digit",
                month: "short",
                year: "numeric",
            }
        );
    }

    function formatDateTime(date) {
        if (!date) return "Not reviewed";

        return new Date(date).toLocaleString("en-IN");
    }

    function getRoleDescription() {
        if (isSystemAdmin) {
            return "Monitor and review inter-institution sharing requests.";
        }

        if (isAdmin) {
            return "Review requests involving your institution.";
        }

        if (isDepartmentHead) {
            return "Monitor equipment access requests from your department.";
        }

        return "Track your submitted inter-institution equipment access requests.";
    }

    return (
        <div className="sharing-requests-page">

            {/* Header */}

            <div className="sharing-page-header">

                <div>
          <span className="sharing-eyebrow">
            RESOURCE SHARING
          </span>

                    <h1>Access Requests</h1>

                    <p>{getRoleDescription()}</p>
                </div>

                <button
                    className="sharing-refresh-btn"
                    onClick={loadRequests}
                    disabled={loading}
                >
                    ↻ Refresh
                </button>

            </div>

            {/* Notifications */}

            {error && (
                <div className="sharing-error">
                    {error}
                </div>
            )}

            {success && (
                <div className="sharing-success">
                    {success}
                </div>
            )}

            {/* Statistics */}

            <div className="sharing-stats-grid">

                <div className="sharing-stat-card">
                    <span>Total Requests</span>
                    <h2>{counts.total}</h2>
                    <small>All requests</small>
                </div>

                <div className="sharing-stat-card">
                    <span>Pending</span>
                    <h2>{counts.pending}</h2>
                    <small>Awaiting first review</small>
                </div>

                <div className="sharing-stat-card">
                    <span>Forwarded</span>
                    <h2>{counts.forwarded}</h2>
                    <small>Awaiting owner review</small>
                </div>

                <div className="sharing-stat-card">
                    <span>Approved</span>
                    <h2>{counts.approved}</h2>
                    <small>Approved requests</small>
                </div>

            </div>

            {/* Workflow Information */}

            <div className="sharing-workflow-panel">

                <h3>Access Request Approval Workflow</h3>

                <div className="sharing-workflow-steps">

                    <div className="sharing-workflow-step">
                        <span>1</span>
                        <div>
                            <strong>Request Submitted</strong>
                            <small>Researcher / Technician</small>
                        </div>
                    </div>

                    <div className="sharing-workflow-arrow">→</div>

                    <div className="sharing-workflow-step">
                        <span>2</span>
                        <div>
                            <strong>Institution Review</strong>
                            <small>Requesting Institution Admin</small>
                        </div>
                    </div>

                    <div className="sharing-workflow-arrow">→</div>

                    <div className="sharing-workflow-step">
                        <span>3</span>
                        <div>
                            <strong>Owner Approval</strong>
                            <small>Equipment Owner Admin</small>
                        </div>
                    </div>

                    <div className="sharing-workflow-arrow">→</div>

                    <div className="sharing-workflow-step">
                        <span>4</span>
                        <div>
                            <strong>Access Granted</strong>
                            <small>Agreement Created</small>
                        </div>
                    </div>

                </div>

            </div>

            {/* Search and Filters */}

            <div className="sharing-filter-panel">

                <input
                    type="text"
                    placeholder="Search equipment, requester or institution..."
                    value={search}
                    onChange={(e) => setSearch(e.target.value)}
                />

                <select
                    value={filter}
                    onChange={(e) => setFilter(e.target.value)}
                >
                    <option value="ALL">All Requests</option>
                    <option value="PENDING">Pending</option>
                    <option value="FORWARDED">Forwarded</option>
                    <option value="APPROVED">Approved</option>
                    <option value="REJECTED">Rejected</option>
                    <option value="WITHDRAWN">Withdrawn</option>
                </select>

            </div>

            {/* Request Table */}

            <div className="sharing-table-container">

                {loading ? (
                    <div className="sharing-empty-state">
                        Loading access requests...
                    </div>
                ) : filteredRequests.length === 0 ? (
                    <div className="sharing-empty-state">
                        <span>📋</span>
                        <h3>No access requests found</h3>
                        <p>
                            No requests match your current search or filter.
                        </p>
                    </div>
                ) : (

                    <table className="sharing-table">

                        <thead>
                        <tr>
                            <th>Request ID</th>
                            <th>Equipment</th>
                            <th>Requester</th>
                            <th>Requesting Institution</th>
                            <th>Equipment Owner</th>
                            <th>Requested Period</th>
                            <th>Status</th>
                            <th>Actions</th>
                        </tr>
                        </thead>

                        <tbody>

                        {filteredRequests.map((request) => (

                            <tr key={request.id}>

                                <td>
                                    <strong>REQ-{request.id}</strong>
                                </td>

                                <td>
                                    <strong>
                                        {request.equipmentName || "Equipment"}
                                    </strong>
                                    <small>
                                        {request.assetTag || "No asset tag"}
                                    </small>
                                </td>

                                <td>
                                    <strong>
                                        {request.requesterName || "—"}
                                    </strong>
                                    <small>
                                        {request.requesterEmail || ""}
                                    </small>
                                </td>

                                <td>
                                    {request.requestingInstitutionName || "—"}
                                </td>

                                <td>
                                    {request.ownerInstitutionName || "—"}
                                </td>

                                <td>
                                    {formatDate(request.startDate)}
                                    <small>
                                        to {formatDate(request.endDate)}
                                    </small>
                                </td>

                                <td>
                    <span
                        className={`sharing-status ${getStatusClass(request.status)}`}
                    >
                      {request.status}
                    </span>
                                </td>

                                <td>

                                    <div className="sharing-action-buttons">

                                        {canReviewAtRequestingInstitution(request) && (
                                            <>
                                                <button
                                                    className="sharing-view-btn"
                                                    onClick={() =>
                                                        openReview(request, "FORWARD")
                                                    }
                                                >
                                                    Forward
                                                </button>

                                                <button
                                                    className="sharing-revoke-btn"
                                                    onClick={() =>
                                                        openReview(
                                                            request,
                                                            "REJECT_REQUESTING"
                                                        )
                                                    }
                                                >
                                                    Reject
                                                </button>
                                            </>
                                        )}

                                        {canReviewAtOwnerInstitution(request) && (
                                            <>
                                                <button
                                                    className="sharing-approve-btn"
                                                    onClick={() =>
                                                        openReview(request, "APPROVE")
                                                    }
                                                >
                                                    Approve
                                                </button>

                                                <button
                                                    className="sharing-revoke-btn"
                                                    onClick={() =>
                                                        openReview(request, "REJECT_OWNER")
                                                    }
                                                >
                                                    Reject
                                                </button>
                                            </>
                                        )}

                                        {canWithdraw(request) && (
                                            <button
                                                className="sharing-cancel-btn"
                                                onClick={() => handleWithdraw(request)}
                                            >
                                                Withdraw
                                            </button>
                                        )}

                                        {!canReviewAtRequestingInstitution(request) &&
                                            !canReviewAtOwnerInstitution(request) &&
                                            !canWithdraw(request) && (
                                                <span className="sharing-no-action">
                            No actions
                          </span>
                                            )}

                                    </div>

                                </td>

                            </tr>

                        ))}

                        </tbody>

                    </table>

                )}

            </div>

            {/* Review Details */}

            {reviewTarget && (

                <div className="sharing-modal-overlay">

                    <div className="sharing-modal sharing-review-modal">

                        <div className="sharing-modal-header">

                            <div>
                <span className="sharing-eyebrow">
                  REQUEST REVIEW
                </span>

                                <h2>
                                    REQ-{reviewTarget.request.id}
                                </h2>
                            </div>

                            <button
                                className="sharing-modal-close"
                                onClick={() => setReviewTarget(null)}
                            >
                                ×
                            </button>

                        </div>

                        <div className="sharing-review-summary">

                            <p>
                                <strong>Equipment:</strong>{" "}
                                {reviewTarget.request.equipmentName}
                            </p>

                            <p>
                                <strong>Requester:</strong>{" "}
                                {reviewTarget.request.requesterName}
                            </p>

                            <p>
                                <strong>Purpose:</strong>{" "}
                                {reviewTarget.request.purpose}
                            </p>

                            <p>
                                <strong>Period:</strong>{" "}
                                {formatDate(reviewTarget.request.startDate)}
                                {" to "}
                                {formatDate(reviewTarget.request.endDate)}
                            </p>

                        </div>

                        <h3>
                            {reviewTarget.action === "FORWARD"
                                ? "Forward Request"
                                : reviewTarget.action === "APPROVE"
                                    ? "Approve Request"
                                    : "Reject Request"}
                        </h3>

                        <p className="sharing-review-description">

                            {reviewTarget.action === "FORWARD"
                                ? "Forward this request to the equipment owner's institution for final approval."
                                : reviewTarget.action === "APPROVE"
                                    ? "Approving will create a sharing agreement and access grant."
                                    : "Please provide the reason for rejecting this request."}

                        </p>

                        <label className="sharing-review-label">
                            Review Remarks
                            {(
                                reviewTarget.action === "REJECT_REQUESTING" ||
                                reviewTarget.action === "REJECT_OWNER"
                            ) && <span> *</span>}
                        </label>

                        <textarea
                            value={remarks}
                            onChange={(e) => setRemarks(e.target.value)}
                            placeholder="Enter review remarks..."
                            rows={4}
                        />

                        <div className="sharing-modal-actions">

                            <button
                                className="sharing-cancel-btn"
                                onClick={() => setReviewTarget(null)}
                                disabled={processing}
                            >
                                Cancel
                            </button>

                            <button
                                className={
                                    reviewTarget.action === "REJECT_REQUESTING" ||
                                    reviewTarget.action === "REJECT_OWNER"
                                        ? "sharing-revoke-btn"
                                        : "sharing-approve-btn"
                                }
                                onClick={handleReviewSubmit}
                                disabled={
                                    processing ||
                                    (
                                        (
                                            reviewTarget.action === "REJECT_REQUESTING" ||
                                            reviewTarget.action === "REJECT_OWNER"
                                        ) &&
                                        !remarks.trim()
                                    )
                                }
                            >
                                {processing
                                    ? "Processing..."
                                    : reviewTarget.action === "FORWARD"
                                        ? "Confirm Forward"
                                        : reviewTarget.action === "APPROVE"
                                            ? "Confirm Approval"
                                            : "Confirm Rejection"}
                            </button>

                        </div>

                    </div>

                </div>

            )}

        </div>
    );
}

export default AccessRequests;
