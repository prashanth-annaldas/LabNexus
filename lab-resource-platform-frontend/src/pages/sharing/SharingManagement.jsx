import { useCallback, useEffect, useState } from "react";
import api from "../../services/api";
import {
    getListingByEquipmentId,
    createSharingListing,
    updateSharingListing,
    activateSharingListing,
    deactivateSharingListing,
} from "../../services/sharingApi";
import { useAuth } from "../../context/AuthContext";
import { useToast } from "../../context/ToastContext";

const EMPTY_FORM = {
    feePerHour: "0",
    externalSharePercentage: "0",
    minNoticeHours: "0",
    maxBookingDurationHours: "8",
    sharingTerms: "",
    active: true,
};

export default function SharingManagement() {
    const { user } = useAuth();
    const toast = useToast();

    const [equipment, setEquipment] = useState([]);
    const [listings, setListings] = useState([]);
    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [selectedEquipment, setSelectedEquipment] = useState(null);
    const [editingListing, setEditingListing] = useState(null);
    const [form, setForm] = useState(EMPTY_FORM);

    const loadData = useCallback(async () => {
        setLoading(true);

        try {
            const response = await api.get("/api/equipment");
            const responseData = response.data;
            const allEquipment = Array.isArray(responseData)
                ? responseData
                : responseData?.content || [];
            console.log("ALL EQUIPMENT FROM BACKEND:", allEquipment);

            const shareableEquipment = allEquipment.filter((item) => {
                if (item.isShareable !== true) return false;

                // Institution administrators can manage only their own institution's equipment.
                if (user?.role === "INSTITUTION_ADMINISTRATOR") {
                    return (
                        String(item.institutionId) === String(user.institutionId)
                    );
                }

                // System administrators can manage equipment across institutions.
                return true;
            });

            setEquipment(shareableEquipment);

            const listingResults = await Promise.all(
                shareableEquipment.map(async (item) => {
                    try {
                        const listingResponse = await getListingByEquipmentId(item.id);
                        return listingResponse.data;
                    } catch (error) {
                        // A 404 means this shareable equipment does not have a listing yet.
                        if (error.response?.status !== 404) {
                            console.error(
                                `Could not load listing for equipment ${item.id}:`,
                                error
                            );
                        }
                        return null;
                    }
                })
            );

            setListings(listingResults.filter(Boolean));
        } catch (error) {
            console.error("Failed to load sharing management data:", error);
            toast.error(
                error.response?.data?.message ||
                "Failed to load shareable equipment."
            );
        } finally {
            setLoading(false);
        }
    }, [user, toast]);

    useEffect(() => {
        loadData();
    }, [loadData]);

    function openCreateForm(item) {
        setSelectedEquipment(item);
        setEditingListing(null);
        setForm(EMPTY_FORM);
    }

    function openEditForm(listing) {
        const item = equipment.find(
            (equipmentItem) =>
                String(equipmentItem.id) === String(listing.equipmentId)
        );

        setSelectedEquipment(item || null);
        setEditingListing(listing);

        setForm({
            feePerHour: String(listing.feePerHour ?? 0),
            externalSharePercentage: String(
                listing.externalSharePercentage ?? 0
            ),
            minNoticeHours: String(listing.minNoticeHours ?? 0),
            maxBookingDurationHours: String(
                listing.maxBookingDurationHours ?? 8
            ),
            sharingTerms: listing.sharingTerms || "",
            active: listing.active,
        });
    }

    function closeForm() {
        setSelectedEquipment(null);
        setEditingListing(null);
        setForm(EMPTY_FORM);
    }

    function updateField(field, value) {
        setForm((previous) => ({
            ...previous,
            [field]: value,
        }));
    }

    async function handleSubmit(event) {
        event.preventDefault();

        if (!selectedEquipment) {
            toast.error("Please select equipment.");
            return;
        }

        const fee = Number(form.feePerHour);
        const sharePercentage = Number(form.externalSharePercentage);
        const noticeHours = Number(form.minNoticeHours);
        const maximumHours = Number(form.maxBookingDurationHours);

        if (!Number.isFinite(fee) || fee < 0) {
            toast.error("Hourly fee must be zero or greater.");
            return;
        }

        if (
            !Number.isFinite(sharePercentage) ||
            sharePercentage < 0 ||
            sharePercentage > 100
        ) {
            toast.error("External share percentage must be between 0 and 100.");
            return;
        }

        if (!Number.isInteger(noticeHours) || noticeHours < 0) {
            toast.error("Minimum notice hours must be zero or greater.");
            return;
        }

        if (!Number.isInteger(maximumHours) || maximumHours < 1) {
            toast.error("Maximum booking duration must be at least 1 hour.");
            return;
        }

        const payload = {
            equipmentId: selectedEquipment.id,
            feePerHour: fee,
            externalSharePercentage: sharePercentage,
            minNoticeHours: noticeHours,
            maxBookingDurationHours: maximumHours,
            sharingTerms: form.sharingTerms.trim(),
            active: form.active,
        };

        setSaving(true);

        try {
            if (editingListing) {
                await updateSharingListing(editingListing.id, payload);
                toast.success("Sharing listing updated successfully.");
            } else {
                await createSharingListing(payload);
                toast.success("Sharing listing created successfully.");
            }

            closeForm();
            await loadData();
        } catch (error) {
            console.error("Could not save sharing listing:", error);
            toast.error(
                error.response?.data?.message ||
                "Could not save the sharing listing."
            );
        } finally {
            setSaving(false);
        }
    }

    async function toggleListing(listing) {
        try {
            if (listing.active) {
                await deactivateSharingListing(listing.id);
                toast.success("Sharing listing deactivated.");
            } else {
                await activateSharingListing(listing.id);
                toast.success("Sharing listing activated.");
            }

            await loadData();
        } catch (error) {
            console.error("Could not change listing status:", error);
            toast.error(
                error.response?.data?.message ||
                "Could not update the listing status."
            );
        }
    }

    const listingByEquipmentId = new Map(
        listings.map((listing) => [
            String(listing.equipmentId),
            listing,
        ])
    );

    const listedCount = listings.length;
    const activeCount = listings.filter((listing) => listing.active).length;
    const unlistedCount = equipment.filter(
        (item) => !listingByEquipmentId.has(String(item.id))
    ).length;

    return (
        <div className="sharing-management-page">
            <div className="sharing-management-header">
                <div>
                    <p className="sharing-management-eyebrow">
                        RESOURCE SHARING
                    </p>
                    <h1>Shared Resource Management</h1>
                    <p>
                        Manage which laboratory equipment is available to other
                        institutions and configure its sharing conditions.
                    </p>
                </div>

                <button
                    type="button"
                    className="sharing-refresh-btn"
                    onClick={loadData}
                    disabled={loading}
                >
                    ↻ Refresh
                </button>
            </div>

            <div className="sharing-management-stats">
                <article className="sharing-management-stat">
                    <span>Shareable Equipment</span>
                    <strong>{equipment.length}</strong>
                </article>

                <article className="sharing-management-stat">
                    <span>Total Listings</span>
                    <strong>{listedCount}</strong>
                </article>

                <article className="sharing-management-stat">
                    <span>Active Listings</span>
                    <strong>{activeCount}</strong>
                </article>

                <article className="sharing-management-stat">
                    <span>Not Yet Listed</span>
                    <strong>{unlistedCount}</strong>
                </article>
            </div>

            <div className="sharing-management-section-heading">
                <div>
                    <h2>Equipment Listings</h2>
                    <p>
                        Only equipment marked as shareable can be listed.
                    </p>
                </div>
            </div>

            {loading ? (
                <div className="sharing-management-state">
                    Loading shareable equipment...
                </div>
            ) : equipment.length === 0 ? (
                <div className="sharing-management-empty">
                    <div className="sharing-management-empty-icon">🔬</div>
                    <h3>No shareable equipment found</h3>
                    <p>
                        There is currently no equipment marked as shareable for
                        your institution. Update an equipment record and enable
                        its shareable setting before creating a listing.
                    </p>
                </div>
            ) : (
                <div className="sharing-management-grid">
                    {equipment.map((item) => {
                        const listing = listingByEquipmentId.get(String(item.id));

                        return (
                            <article
                                className="sharing-management-card"
                                key={item.id}
                            >
                                <div className="sharing-management-card-top">
                  <span className="sharing-equipment-id">
                    {item.assetTag || `Equipment #${item.id}`}
                  </span>

                                    {listing ? (
                                        <span
                                            className={`sharing-listing-status ${
                                                listing.active ? "active" : "inactive"
                                            }`}
                                        >
                      {listing.active ? "Active listing" : "Inactive"}
                    </span>
                                    ) : (
                                        <span className="sharing-listing-status unlisted">
                      Not listed
                    </span>
                                    )}
                                </div>

                                <h3>{item.name}</h3>

                                <div className="sharing-equipment-details">
                                    {item.category && (
                                        <span>
                      <strong>Category:</strong> {item.category}
                    </span>
                                    )}

                                    {item.model && (
                                        <span>
                      <strong>Model:</strong> {item.model}
                    </span>
                                    )}

                                    {item.location && (
                                        <span>
                      <strong>Location:</strong> {item.location}
                    </span>
                                    )}
                                </div>

                                {listing ? (
                                    <div className="sharing-listing-summary">
                                        <div>
                                            <span>Fee per hour</span>
                                            <strong>₹{listing.feePerHour}</strong>
                                        </div>

                                        <div>
                                            <span>External share</span>
                                            <strong>
                                                {listing.externalSharePercentage}%
                                            </strong>
                                        </div>

                                        <div>
                                            <span>Max duration</span>
                                            <strong>
                                                {listing.maxBookingDurationHours} hours
                                            </strong>
                                        </div>
                                    </div>
                                ) : (
                                    <p className="sharing-unlisted-description">
                                        This equipment is shareable but does not have a
                                        sharing listing yet.
                                    </p>
                                )}

                                <div className="sharing-management-card-actions">
                                    {listing ? (
                                        <>
                                            <button
                                                type="button"
                                                className="sharing-primary-btn"
                                                onClick={() => openEditForm(listing)}
                                            >
                                                Edit Listing
                                            </button>

                                            <button
                                                type="button"
                                                className={
                                                    listing.active
                                                        ? "sharing-danger-btn"
                                                        : "sharing-secondary-btn"
                                                }
                                                onClick={() => toggleListing(listing)}
                                            >
                                                {listing.active ? "Deactivate" : "Activate"}
                                            </button>
                                        </>
                                    ) : (
                                        <button
                                            type="button"
                                            className="sharing-primary-btn"
                                            onClick={() => openCreateForm(item)}
                                        >
                                            + Create Listing
                                        </button>
                                    )}
                                </div>
                            </article>
                        );
                    })}
                </div>
            )}

            {selectedEquipment && (
                <div
                    className="sharing-management-modal-overlay"
                    onClick={closeForm}
                >
                    <div
                        className="sharing-management-modal"
                        onClick={(event) => event.stopPropagation()}
                    >
                        <div className="sharing-management-modal-header">
                            <div>
                                <p className="sharing-management-eyebrow">
                                    {editingListing ? "UPDATE LISTING" : "NEW LISTING"}
                                </p>
                                <h2>
                                    {editingListing
                                        ? "Edit Sharing Listing"
                                        : "Create Sharing Listing"}
                                </h2>
                                <p>{selectedEquipment.name}</p>
                            </div>

                            <button
                                type="button"
                                className="sharing-modal-close"
                                onClick={closeForm}
                                aria-label="Close"
                                disabled={saving}
                            >
                                ×
                            </button>
                        </div>

                        <form onSubmit={handleSubmit}>
                            <div className="sharing-form-grid">
                                <div className="sharing-form-field">
                                    <label htmlFor="sharing-fee">
                                        Fee per hour (₹)
                                    </label>
                                    <input
                                        id="sharing-fee"
                                        type="number"
                                        min="0"
                                        step="0.01"
                                        required
                                        value={form.feePerHour}
                                        onChange={(event) =>
                                            updateField("feePerHour", event.target.value)
                                        }
                                    />
                                </div>

                                <div className="sharing-form-field">
                                    <label htmlFor="sharing-percentage">
                                        External share percentage (%)
                                    </label>
                                    <input
                                        id="sharing-percentage"
                                        type="number"
                                        min="0"
                                        max="100"
                                        step="0.01"
                                        required
                                        value={form.externalSharePercentage}
                                        onChange={(event) =>
                                            updateField(
                                                "externalSharePercentage",
                                                event.target.value
                                            )
                                        }
                                    />
                                </div>

                                <div className="sharing-form-field">
                                    <label htmlFor="sharing-notice">
                                        Minimum notice (hours)
                                    </label>
                                    <input
                                        id="sharing-notice"
                                        type="number"
                                        min="0"
                                        step="1"
                                        required
                                        value={form.minNoticeHours}
                                        onChange={(event) =>
                                            updateField("minNoticeHours", event.target.value)
                                        }
                                    />
                                </div>

                                <div className="sharing-form-field">
                                    <label htmlFor="sharing-duration">
                                        Maximum booking duration (hours)
                                    </label>
                                    <input
                                        id="sharing-duration"
                                        type="number"
                                        min="1"
                                        step="1"
                                        required
                                        value={form.maxBookingDurationHours}
                                        onChange={(event) =>
                                            updateField(
                                                "maxBookingDurationHours",
                                                event.target.value
                                            )
                                        }
                                    />
                                </div>
                            </div>

                            <div className="sharing-form-field sharing-terms-field">
                                <label htmlFor="sharing-terms">
                                    Sharing terms and conditions
                                </label>
                                <textarea
                                    id="sharing-terms"
                                    rows="5"
                                    maxLength="3000"
                                    value={form.sharingTerms}
                                    onChange={(event) =>
                                        updateField("sharingTerms", event.target.value)
                                    }
                                    placeholder="Describe access conditions, safety requirements, operating instructions, or other terms..."
                                />
                                <small>
                                    {form.sharingTerms.length}/3000 characters
                                </small>
                            </div>

                            <label className="sharing-active-checkbox">
                                <input
                                    type="checkbox"
                                    checked={form.active}
                                    onChange={(event) =>
                                        updateField("active", event.target.checked)
                                    }
                                />
                                Make this listing active
                            </label>

                            <div className="sharing-management-modal-actions">
                                <button
                                    type="button"
                                    className="sharing-secondary-btn"
                                    onClick={closeForm}
                                    disabled={saving}
                                >
                                    Cancel
                                </button>

                                <button
                                    type="submit"
                                    className="sharing-primary-btn"
                                    disabled={saving}
                                >
                                    {saving
                                        ? "Saving..."
                                        : editingListing
                                            ? "Save Changes"
                                            : "Create Listing"}
                                </button>
                            </div>
                        </form>
                    </div>
                </div>
            )}
        </div>
    );
}