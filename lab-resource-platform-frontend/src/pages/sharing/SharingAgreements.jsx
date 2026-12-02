
import { useCallback, useEffect, useMemo, useState } from "react";
import { useAuth } from "../../context/AuthContext";
import {
    getSharingAgreements,
    getAgreementGrants,
    revokeSharingAgreement,
    revokeAccessGrant,
} from "../../services/sharingApi";

function SharingAgreements() {
    const { user } = useAuth();

    const [agreements, setAgreements] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [search, setSearch] = useState("");
    const [filter, setFilter] = useState("ALL");

    const [selectedAgreement, setSelectedAgreement] = useState(null);
    const [grants, setGrants] = useState([]);
    const [loadingGrants, setLoadingGrants] = useState(false);

    const [revokeTarget, setRevokeTarget] = useState(null);
    const [revokeReason, setRevokeReason] = useState("");
    const [submitting, setSubmitting] = useState(false);

    const isSystemAdmin = user?.role === "SYSTEM_ADMINISTRATOR";

    const loadAgreements = useCallback(async () => {
        try {
            setLoading(true);
            setError("");

            const response = await getSharingAgreements({
                page: 0,
                size: 100,
            });

            setAgreements(response.data?.content || []);
        } catch (err) {
            setError(
                err.response?.data?.message ||
                "Unable to load sharing agreements."
            );
        } finally {
            setLoading(false);
        }
    }, []);

    useEffect(() => {
        loadAgreements();
    }, [loadAgreements]);

    const filteredAgreements = useMemo(() => {
        return agreements.filter((agreement) => {
            const keyword = search.toLowerCase();

            const matchesSearch =
                String(agreement.id).includes(keyword) ||
                agreement.equipmentName?.toLowerCase().includes(keyword) ||
                agreement.ownerInstitutionName?.toLowerCase().includes(keyword) ||
                agreement.partnerInstitutionName?.toLowerCase().includes(keyword);

            const status = agreement.expired
                ? "EXPIRED"
                : agreement.status;

            const matchesStatus =
                filter === "ALL" || status === filter;

            return matchesSearch && matchesStatus;
        });
    }, [agreements, search, filter]);

    const activeCount = agreements.filter(
        (a) => a.status === "ACTIVE" && !a.expired
    ).length;

    const expiredCount = agreements.filter(
        (a) => a.expired
    ).length;

    const revokedCount = agreements.filter(
        (a) => a.status === "REVOKED"
    ).length;

    async function handleViewDetails(agreement) {
        setSelectedAgreement(agreement);
        setGrants([]);

        try {
            setLoadingGrants(true);

            const response = await getAgreementGrants(agreement.id);
            setGrants(response.data || []);
        } catch (err) {
            console.error("Unable to load agreement grants:", err);
        } finally {
            setLoadingGrants(false);
        }
    }

    async function handleRevoke() {
        if (!revokeTarget || !revokeReason.trim()) {
            return;
        }

        try {
            setSubmitting(true);

            if (revokeTarget.type === "AGREEMENT") {
                await revokeSharingAgreement(
                    revokeTarget.id,
                    revokeReason.trim()
                );
            } else {
                await revokeAccessGrant(
                    revokeTarget.id,
                    revokeReason.trim()
                );
            }

            setRevokeTarget(null);
            setRevokeReason("");

            await loadAgreements();

            if (selectedAgreement) {
                await handleViewDetails(selectedAgreement);
            }
        } catch (err) {
            setError(
                err.response?.data?.message ||
                "Unable to revoke access."
            );
        } finally {
            setSubmitting(false);
        }
    }

    function canRevokeAgreement(agreement) {
        return (
            agreement.status === "ACTIVE" &&
            !agreement.expired &&
            (
                isSystemAdmin ||
                (
                    user?.role === "INSTITUTION_ADMINISTRATOR" &&
                    Number(user?.institutionId) ===
                    Number(agreement.ownerInstitutionId)
                )
            )
        );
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

    function getStatus(agreement) {
        if (agreement.expired) return "EXPIRED";
        return agreement.status;
    }

    function formatCurrency(value) {
        return new Intl.NumberFormat("en-IN", {
            style: "currency",
            currency: "INR",
            maximumFractionDigits: 2,
        }).format(Number(value || 0));
    }

    return (
        <div className="sharing-agreements-page">

            <div className="sharing-page-header">
                <div>
          <span className="sharing-eyebrow">
            RESOURCE SHARING
          </span>

                    <h1>Sharing Agreements</h1>

                    <p>
                        Manage agreements and access permissions
                        between partner institutions.
                    </p>
                </div>

                <button
                    className="sharing-refresh-btn"
                    onClick={loadAgreements}
                    disabled={loading}
                >
                    ↻ Refresh
                </button>
            </div>

            {/* Statistics */}

            <div className="sharing-stats-grid">

                <div className="sharing-stat-card">
                    <span>Total Agreements</span>
                    <h2>{agreements.length}</h2>
                    <small>All recorded agreements</small>
                </div>

                <div className="sharing-stat-card">
                    <span>Active Agreements</span>
                    <h2>{activeCount}</h2>
                    <small>Currently valid agreements</small>
                </div>

                <div className="sharing-stat-card">
                    <span>Expired Agreements</span>
                    <h2>{expiredCount}</h2>
                    <small>Past validity period</small>
                </div>

                <div className="sharing-stat-card">
                    <span>Revoked Agreements</span>
                    <h2>{revokedCount}</h2>
                    <small>Access agreements revoked</small>
                </div>

            </div>

            {/* Search and Filters */}

            <div className="sharing-filter-panel">

                <input
                    type="text"
                    placeholder="Search equipment, institution or agreement ID..."
                    value={search}
                    onChange={(e) => setSearch(e.target.value)}
                />

                <select
                    value={filter}
                    onChange={(e) => setFilter(e.target.value)}
                >
                    <option value="ALL">All Agreements</option>
                    <option value="ACTIVE">Active</option>
                    <option value="EXPIRED">Expired</option>
                    <option value="REVOKED">Revoked</option>
                </select>

            </div>

            {error && (
                <div className="sharing-error">
                    {error}
                </div>
            )}

            {/* Agreements Table */}

            <div className="sharing-table-container">

                {loading ? (
                    <div className="sharing-empty-state">
                        Loading agreements...
                    </div>
                ) : filteredAgreements.length === 0 ? (
                    <div className="sharing-empty-state">
                        <span>📄</span>
                        <h3>No agreements found</h3>
                        <p>
                            No agreements match your current search or filter.
                        </p>
                    </div>
                ) : (

                    <table className="sharing-table">

                        <thead>
                        <tr>
                            <th>Agreement</th>
                            <th>Equipment</th>
                            <th>Owner Institution</th>
                            <th>Partner Institution</th>
                            <th>Validity</th>
                            <th>Fee / Hour</th>
                            <th>Status</th>
                            <th>Actions</th>
                        </tr>
                        </thead>

                        <tbody>
                        {filteredAgreements.map((agreement) => {

                            const status = getStatus(agreement);

                            return (
                                <tr key={agreement.id}>

                                    <td>
                                        <strong>AGR-{agreement.id}</strong>
                                    </td>

                                    <td>
                                        <strong>
                                            {agreement.equipmentName || "Equipment"}
                                        </strong>
                                        <small>
                                            {agreement.assetTag || "No asset tag"}
                                        </small>
                                    </td>

                                    <td>
                                        {agreement.ownerInstitutionName || "—"}
                                    </td>

                                    <td>
                                        {agreement.partnerInstitutionName || "—"}
                                    </td>

                                    <td>
                                        {formatDate(agreement.startDate)}
                                        <small>
                                            to {formatDate(agreement.endDate)}
                                        </small>
                                    </td>

                                    <td>
                                        {formatCurrency(agreement.feePerHour)}
                                    </td>

                                    <td>
                      <span
                          className={`sharing-status ${status.toLowerCase()}`}
                      >
                        {status}
                      </span>
                                    </td>

                                    <td>
                                        <div className="sharing-action-buttons">

                                            <button
                                                className="sharing-view-btn"
                                                onClick={() =>
                                                    handleViewDetails(agreement)
                                                }
                                            >
                                                View
                                            </button>

                                            {canRevokeAgreement(agreement) && (
                                                <button
                                                    className="sharing-revoke-btn"
                                                    onClick={() =>
                                                        setRevokeTarget({
                                                            id: agreement.id,
                                                            type: "AGREEMENT",
                                                        })
                                                    }
                                                >
                                                    Revoke
                                                </button>
                                            )}

                                        </div>
                                    </td>

                                </tr>
                            );
                        })}
                        </tbody>

                    </table>
                )}

            </div>

            {/* Agreement Details Modal */}

            {selectedAgreement && (
                <div className="sharing-modal-overlay">

                    <div className="sharing-modal">

                        <div className="sharing-modal-header">
                            <div>
                <span className="sharing-eyebrow">
                  AGREEMENT DETAILS
                </span>

                                <h2>
                                    AGR-{selectedAgreement.id}
                                </h2>
                            </div>

                            <button
                                onClick={() => setSelectedAgreement(null)}
                                className="sharing-modal-close"
                            >
                                ×
                            </button>
                        </div>

                        <div className="sharing-detail-grid">

                            <div>
                                <span>Equipment</span>
                                <strong>
                                    {selectedAgreement.equipmentName}
                                </strong>
                            </div>

                            <div>
                                <span>Asset Tag</span>
                                <strong>
                                    {selectedAgreement.assetTag || "—"}
                                </strong>
                            </div>

                            <div>
                                <span>Owner Institution</span>
                                <strong>
                                    {selectedAgreement.ownerInstitutionName}
                                </strong>
                            </div>

                            <div>
                                <span>Partner Institution</span>
                                <strong>
                                    {selectedAgreement.partnerInstitutionName}
                                </strong>
                            </div>

                            <div>
                                <span>Allowed Time</span>
                                <strong>
                                    {selectedAgreement.allowedStartTime || "—"}
                                    {" - "}
                                    {selectedAgreement.allowedEndTime || "—"}
                                </strong>
                            </div>

                            <div>
                                <span>Hourly Fee</span>
                                <strong>
                                    {formatCurrency(selectedAgreement.feePerHour)}
                                </strong>
                            </div>

                        </div>

                        <h3 className="sharing-grants-heading">
                            Access Grants
                        </h3>

                        {loadingGrants ? (
                            <p>Loading access grants...</p>
                        ) : grants.length === 0 ? (
                            <p>No access grants available.</p>
                        ) : (

                            <div className="sharing-grants-list">

                                {grants.map((grant) => {

                                    const canRevokeGrant =
                                        grant.status === "ACTIVE" &&
                                        (
                                            isSystemAdmin ||
                                            (
                                                user?.role === "INSTITUTION_ADMINISTRATOR" &&
                                                Number(user?.institutionId) ===
                                                Number(selectedAgreement.ownerInstitutionId)
                                            )
                                        );

                                    return (
                                        <div
                                            className="sharing-grant-item"
                                            key={grant.id}
                                        >

                                            <div>
                                                <strong>{grant.userName}</strong>
                                                <small>{grant.userEmail}</small>
                                                <span
                                                    className={`sharing-status ${grant.status.toLowerCase()}`}
                                                >
                          {grant.status}
                        </span>
                                            </div>

                                            {canRevokeGrant && (
                                                <button
                                                    className="sharing-revoke-btn"
                                                    onClick={() =>
                                                        setRevokeTarget({
                                                            id: grant.id,
                                                            type: "GRANT",
                                                        })
                                                    }
                                                >
                                                    Revoke Access
                                                </button>
                                            )}

                                        </div>
                                    );
                                })}

                            </div>
                        )}

                        {selectedAgreement.revocationReason && (
                            <div className="sharing-revocation-info">
                                <strong>Revocation reason:</strong>
                                <p>{selectedAgreement.revocationReason}</p>
                            </div>
                        )}

                    </div>

                </div>
            )}

            {/* Revoke Confirmation Modal */}

            {revokeTarget && (
                <div className="sharing-modal-overlay">

                    <div className="sharing-modal sharing-revoke-modal">

                        <h2>
                            Revoke {revokeTarget.type === "AGREEMENT"
                            ? "Agreement"
                            : "Access"}
                        </h2>

                        <p>
                            Please provide a reason for revoking this access.
                            This action may affect future bookings.
                        </p>

                        <textarea
                            value={revokeReason}
                            onChange={(e) => setRevokeReason(e.target.value)}
                            placeholder="Enter revocation reason..."
                            rows={4}
                        />

                        <div className="sharing-modal-actions">

                            <button
                                className="sharing-cancel-btn"
                                onClick={() => {
                                    setRevokeTarget(null);
                                    setRevokeReason("");
                                }}
                                disabled={submitting}
                            >
                                Cancel
                            </button>

                            <button
                                className="sharing-revoke-btn"
                                onClick={handleRevoke}
                                disabled={submitting || !revokeReason.trim()}
                            >
                                {submitting ? "Processing..." : "Confirm Revoke"}
                            </button>

                        </div>

                    </div>

                </div>
            )}

        </div>
    );
}

export default SharingAgreements;
