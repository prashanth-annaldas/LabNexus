import { useCallback, useEffect, useMemo, useState } from "react";
import { createAccessRequest, discoverSharedEquipment } from "../../services/sharingApi";
import { useToast } from "../../context/ToastContext";

const today = () => new Date().toISOString().slice(0, 10);

function getErrorMessage(error) {
    return (
        error?.response?.data?.message ||
        error?.response?.data?.error ||
        (typeof error?.response?.data === "string" ? error.response.data : null) ||
        "The request could not be completed. Please try again."
    );
}

function formatCurrency(value) {
    const amount = Number(value || 0);
    return new Intl.NumberFormat("en-IN", {
        style: "currency",
        currency: "INR",
        maximumFractionDigits: 2,
    }).format(amount);
}

function statusLabel(status) {
    if (!status) return "Not requested";
    return String(status).replaceAll("_", " ").toLowerCase().replace(/\b\w/g, (c) => c.toUpperCase());
}

export default function EquipmentDiscovery() {
    const toast = useToast();
    const [listings, setListings] = useState([]);
    const [loading, setLoading] = useState(true);
    const [submitting, setSubmitting] = useState(false);
    const [keyword, setKeyword] = useState("");
    const [institutionId, setInstitutionId] = useState("");
    const [categoryId, setCategoryId] = useState("");
    const [page, setPage] = useState(0);
    const [totalPages, setTotalPages] = useState(0);
    const [selectedListing, setSelectedListing] = useState(null);
    const [requestForm, setRequestForm] = useState({
        purpose: "",
        startDate: today(),
        endDate: today(),
    });

    const loadListings = useCallback(async (nextPage) => {
        setLoading(true);
        try {
            const response = await discoverSharedEquipment({
                page: nextPage,
                size: 9,
                keyword: keyword.trim(),
                institutionId,
                categoryId,
            });
            const result = response.data;
            setListings(Array.isArray(result) ? result : result?.content || []);
            setTotalPages(result?.totalPages || 0);
            setPage(result?.number ?? nextPage);
        } catch (error) {
            toast.error(getErrorMessage(error));
            setListings([]);
        } finally {
            setLoading(false);
        }
    }, [categoryId, institutionId, keyword, toast]);

    useEffect(() => {
        loadListings(0);
    }, [loadListings]); // Search/filter changes reset to the first page.

    const categories = useMemo(() => {
        const map = new Map();
        listings.forEach((item) => {
            if (item.categoryId && item.categoryName) map.set(String(item.categoryId), item.categoryName);
        });
        return [...map.entries()].map(([id, name]) => ({ id, name }));
    }, [listings]);

    const institutions = useMemo(() => {
        const map = new Map();
        listings.forEach((item) => {
            if (item.ownerInstitutionId && item.ownerInstitutionName) {
                map.set(String(item.ownerInstitutionId), item.ownerInstitutionName);
            }
        });
        return [...map.entries()].map(([id, name]) => ({ id, name }));
    }, [listings]);

    function openRequestForm(listing) {
        setSelectedListing(listing);
        setRequestForm({ purpose: "", startDate: today(), endDate: today() });
    }

    async function handleSubmitRequest(event) {
        event.preventDefault();
        if (!selectedListing) return;
        if (requestForm.endDate < requestForm.startDate) {
            toast.warning("End date must be on or after the start date.");
            return;
        }

        setSubmitting(true);
        try {
            await createAccessRequest({
                equipmentId: selectedListing.equipmentId,
                purpose: requestForm.purpose.trim(),
                startDate: requestForm.startDate,
                endDate: requestForm.endDate,
            });
            toast.success("Access request submitted successfully.");
            setSelectedListing(null);
            await loadListings(page);
        } catch (error) {
            toast.error(getErrorMessage(error));
        } finally {
            setSubmitting(false);
        }
    }

    return (
        <div className="sharing-page">
            <header className="sharing-page-header">
                <div>
                    <p className="sharing-eyebrow">INTER-INSTITUTIONAL NETWORK</p>
                    <h1>Shared Equipment Discovery</h1>
                    <p>Discover laboratory equipment made available by partner institutions and request access.</p>
                </div>
                <div className="sharing-header-stat">
                    <span className="sharing-stat-icon">⌕</span>
                    <div><strong>{listings.length}</strong><small>Listings on this page</small></div>
                </div>
            </header>

            <section className="sharing-filter-panel" aria-label="Equipment filters">
                <label className="sharing-search-field">
                    <span>Search equipment</span>
                    <input
                        value={keyword}
                        onChange={(event) => setKeyword(event.target.value)}
                        placeholder="Search by equipment, asset tag or description..."
                    />
                </label>
                <label>
                    <span>Institution</span>
                    <select value={institutionId} onChange={(event) => setInstitutionId(event.target.value)}>
                        <option value="">All institutions</option>
                        {institutions.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
                    </select>
                </label>
                <label>
                    <span>Category</span>
                    <select value={categoryId} onChange={(event) => setCategoryId(event.target.value)}>
                        <option value="">All categories</option>
                        {categories.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
                    </select>
                </label>
                <button className="sharing-reset-button" type="button" onClick={() => {
                    setKeyword(""); setInstitutionId(""); setCategoryId(""); setPage(0);
                }}>Clear filters</button>
            </section>

            {loading ? (
                <div className="sharing-state-card"><span className="sharing-spinner" />Loading shared equipment...</div>
            ) : listings.length === 0 ? (
                <div className="sharing-state-card">
                    <div className="sharing-empty-icon">⌕</div>
                    <h2>No shared equipment found</h2>
                    <p>Try another search term or clear your filters. Partner institutions' active listings will appear here.</p>
                    <button type="button" className="sharing-secondary-button" onClick={() => {
                        setKeyword(""); setInstitutionId(""); setCategoryId("");
                    }}>Clear filters</button>
                </div>
            ) : (
                <div className="sharing-equipment-grid">
                    {listings.map((item) => {
                        const userStatus = item.userStatus || {};
                        const hasAgreement = Boolean(userStatus.hasActiveAgreement);
                        const requestStatus = userStatus.latestRequestStatus;
                        const requestInProgress = requestStatus && !["REJECTED", "WITHDRAWN"].includes(requestStatus);
                        return (
                            <article className="sharing-equipment-card" key={item.listingId}>
                                <div className="sharing-card-topline">
                                    <span className="sharing-category-tag">{item.categoryName || "Laboratory equipment"}</span>
                                    <span className={`sharing-status ${item.active ? "is-active" : "is-inactive"}`}>
                    {item.active ? "Available to request" : "Inactive"}
                  </span>
                                </div>
                                <div className="sharing-equipment-symbol">⚗</div>
                                <h2>{item.equipmentName || "Unnamed equipment"}</h2>
                                <p className="sharing-institution-name">{item.ownerInstitutionName || "Partner institution"}</p>
                                {item.assetTag && <p className="sharing-asset-tag">Asset ID: {item.assetTag}</p>}
                                <p className="sharing-equipment-description">{item.description || "No equipment description has been provided."}</p>

                                <div className="sharing-card-facts">
                                    <div><small>Usage fee</small><strong>{formatCurrency(item.feePerHour)}<span>/hr</span></strong></div>
                                    <div><small>Minimum notice</small><strong>{item.minNoticeHours ?? 0} hrs</strong></div>
                                    <div><small>Max duration</small><strong>{item.maxBookingDurationHours ?? "—"} hrs</strong></div>
                                </div>
                                {item.sharingTerms && <p className="sharing-terms"><strong>Terms:</strong> {item.sharingTerms}</p>}

                                {requestStatus && (
                                    <div className="sharing-request-state">
                                        Your latest request: <strong>{statusLabel(requestStatus)}</strong>
                                    </div>
                                )}
                                {hasAgreement && (
                                    <div className="sharing-agreement-state">✓ Active access agreement</div>
                                )}
                                <button
                                    type="button"
                                    className="sharing-primary-button sharing-card-action"
                                    disabled={!item.active || hasAgreement || requestInProgress}
                                    onClick={() => openRequestForm(item)}
                                >
                                    {hasAgreement ? "Access already approved" : requestInProgress ? "Request under review" : !item.active ? "Listing unavailable" : "Request access"}
                                </button>
                            </article>
                        );
                    })}
                </div>
            )}

            {!loading && totalPages > 1 && (
                <div className="sharing-pagination">
                    <button type="button" disabled={page <= 0} onClick={() => loadListings(page - 1)}>Previous</button>
                    <span>Page {page + 1} of {totalPages}</span>
                    <button type="button" disabled={page + 1 >= totalPages} onClick={() => loadListings(page + 1)}>Next</button>
                </div>
            )}

            {selectedListing && (
                <div className="sharing-modal-backdrop" role="presentation" onMouseDown={(event) => {
                    if (event.target === event.currentTarget) setSelectedListing(null);
                }}>
                    <section className="sharing-request-modal" role="dialog" aria-modal="true" aria-labelledby="sharing-request-title">
                        <button type="button" className="sharing-modal-close" onClick={() => setSelectedListing(null)} aria-label="Close">×</button>
                        <p className="sharing-eyebrow">ACCESS REQUEST</p>
                        <h2 id="sharing-request-title">Request shared equipment</h2>
                        <p className="sharing-modal-equipment">{selectedListing.equipmentName} · {selectedListing.ownerInstitutionName}</p>
                        <form onSubmit={handleSubmitRequest}>
                            <label>
                                <span>Purpose of use</span>
                                <textarea
                                    required
                                    maxLength={500}
                                    rows={4}
                                    value={requestForm.purpose}
                                    onChange={(event) => setRequestForm((prev) => ({ ...prev, purpose: event.target.value }))}
                                    placeholder="Explain your research or laboratory requirement..."
                                />
                                <small>{requestForm.purpose.length}/500 characters</small>
                            </label>
                            <div className="sharing-date-fields">
                                <label>
                                    <span>Access start date</span>
                                    <input type="date" required min={today()} value={requestForm.startDate}
                                           onChange={(event) => setRequestForm((prev) => ({ ...prev, startDate: event.target.value, endDate: prev.endDate < event.target.value ? event.target.value : prev.endDate }))} />
                                </label>
                                <label>
                                    <span>Access end date</span>
                                    <input type="date" required min={requestForm.startDate} value={requestForm.endDate}
                                           onChange={(event) => setRequestForm((prev) => ({ ...prev, endDate: event.target.value }))} />
                                </label>
                            </div>
                            <div className="sharing-modal-note">Your request will follow your institution's approval process and the equipment owner's final review.</div>
                            <div className="sharing-modal-actions">
                                <button type="button" className="sharing-secondary-button" onClick={() => setSelectedListing(null)}>Cancel</button>
                                <button type="submit" className="sharing-primary-button" disabled={submitting}>
                                    {submitting ? "Submitting..." : "Submit access request"}
                                </button>
                            </div>
                        </form>
                    </section>
                </div>
            )}
        </div>
    );
}
