
import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
    discoverSharedEquipment,
    getSharedEquipmentSchedule,
} from "../../services/sharingApi";
import api from "../../services/api";
import { useToast } from "../../context/ToastContext";

export default function ExternalBookingPage() {
    const navigate = useNavigate();
    const toast = useToast();

    const [equipment, setEquipment] = useState([]);
    const [loading, setLoading] = useState(true);
    const [keyword, setKeyword] = useState("");
    const [selected, setSelected] = useState(null);
    const [schedule, setSchedule] = useState(null);
    const [loadingSchedule, setLoadingSchedule] = useState(false);
    const [submitting, setSubmitting] = useState(false);

    const [form, setForm] = useState({
        startTime: "",
        endTime: "",
        purpose: "",
    });

    const loadEquipment = async () => {
        setLoading(true);
        try {
            const response = await discoverSharedEquipment({
                page: 0,
                size: 50,
                keyword,
            });

            const data = response.data;
            setEquipment(
                Array.isArray(data) ? data : data?.content || []
            );
        } catch (error) {
            toast.error(
                error.response?.data?.message ||
                "Unable to load shared equipment."
            );
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        loadEquipment();
    }, []);

    async function openBooking(item) {
        setSelected(item);
        setSchedule(null);
        setForm({
            startTime: "",
            endTime: "",
            purpose: "",
        });

        setLoadingSchedule(true);

        try {
            const today = new Date().toLocaleDateString("en-CA", {
                timeZone: "Asia/Kolkata",
            });

            const end = new Date();
            end.setDate(end.getDate() + 7);

            const endDate = end.toLocaleDateString("en-CA", {
                timeZone: "Asia/Kolkata",
            });

            const response = await getSharedEquipmentSchedule(
                item.equipmentId,
                today,
                endDate
            );

            setSchedule(response.data);
        } catch (error) {
            toast.error(
                error.response?.data?.message ||
                "Unable to load equipment schedule."
            );
        } finally {
            setLoadingSchedule(false);
        }
    }

    async function submitBooking(event) {
        event.preventDefault();

        if (!selected?.userStatus?.hasActiveAgreement) {
            toast.error("An active sharing agreement is required.");
            return;
        }

        if (!form.startTime || !form.endTime || !form.purpose.trim()) {
            toast.error("Please complete all booking fields.");
            return;
        }

        const start = new Date(form.startTime);
        const end = new Date(form.endTime);

        if (start <= new Date()) {
            toast.error("Choose a future booking time.");
            return;
        }

        if (end <= start) {
            toast.error("End time must be after start time.");
            return;
        }

        const duration =
            (end.getTime() - start.getTime()) / 3600000;

        if (
            selected.maxBookingDurationHours &&
            duration > selected.maxBookingDurationHours
        ) {
            toast.error(
                `Maximum booking duration is ${selected.maxBookingDurationHours} hours.`
            );
            return;
        }

        setSubmitting(true);

        try {
            await api.post("/api/bookings", {
                equipmentId: Number(selected.equipmentId),
                startTime: start.toISOString(),
                endTime: end.toISOString(),
                purpose: form.purpose.trim(),
            });

            toast.success("External booking submitted successfully.");

            setSelected(null);
            navigate("/dashboard/student/bookings");
        } catch (error) {
            toast.error(
                error.response?.data?.message ||
                "Booking failed. Check your access and availability."
            );
        } finally {
            setSubmitting(false);
        }
    }

    function closeModal() {
        setSelected(null);
        setSchedule(null);
    }

    return (
        <div className="external-booking-page">

            <div className="external-booking-header">
                <div>
          <span className="sharing-management-eyebrow">
            RESOURCE SHARING
          </span>
                    <h1>External Equipment Booking</h1>
                    <p>
                        Discover laboratory equipment shared by other
                        institutions and reserve available resources.
                    </p>
                </div>

                <button
                    className="sharing-refresh-btn"
                    onClick={loadEquipment}
                    disabled={loading}
                >
                    ↻ Refresh
                </button>
            </div>

            <div className="external-booking-search">
                <input
                    type="text"
                    placeholder="Search shared equipment..."
                    value={keyword}
                    onChange={(e) => setKeyword(e.target.value)}
                    onKeyDown={(e) => {
                        if (e.key === "Enter") loadEquipment();
                    }}
                />

                <button
                    className="sharing-primary-btn"
                    onClick={loadEquipment}
                >
                    Search
                </button>
            </div>

            {loading ? (
                <div className="sharing-management-state">
                    Loading shared equipment...
                </div>
            ) : equipment.length === 0 ? (
                <div className="sharing-management-empty">
                    <div className="sharing-management-empty-icon">
                        🔬
                    </div>
                    <h3>No shared equipment available</h3>
                    <p>
                        No matching active sharing listings were found.
                    </p>
                </div>
            ) : (
                <div className="external-booking-grid">
                    {equipment.map((item) => {
                        const access = item.userStatus;
                        const hasAgreement =
                            access?.hasActiveAgreement === true;

                        return (
                            <article
                                className="external-booking-card"
                                key={item.listingId}
                            >
                                <div className="external-booking-card-top">
                                    <span>#{item.assetTag || item.equipmentId}</span>
                                    <span className="sharing-listing-status active">
                    Active
                  </span>
                                </div>

                                <h3>{item.equipmentName}</h3>

                                <p className="external-booking-description">
                                    {item.description ||
                                        "Shared laboratory equipment."}
                                </p>

                                <div className="external-booking-details">
                                    <p>
                                        <strong>Institution:</strong>{" "}
                                        {item.ownerInstitutionName || "N/A"}
                                    </p>
                                    <p>
                                        <strong>Category:</strong>{" "}
                                        {item.categoryName || "N/A"}
                                    </p>
                                    <p>
                                        <strong>Hourly Fee:</strong>{" "}
                                        ₹{item.feePerHour ?? 0}
                                    </p>
                                    <p>
                                        <strong>Maximum Duration:</strong>{" "}
                                        {item.maxBookingDurationHours} hours
                                    </p>
                                </div>

                                <div className="external-booking-access">
                                    {hasAgreement ? (
                                        <span className="sharing-listing-status active">
                      Access Approved
                    </span>
                                    ) : (
                                        <span className="sharing-listing-status inactive">
                      Access Required
                    </span>
                                    )}
                                </div>

                                <button
                                    className="sharing-primary-btn"
                                    onClick={() => openBooking(item)}
                                >
                                    {hasAgreement
                                        ? "Check Availability & Book"
                                        : "View Access Status"}
                                </button>
                            </article>
                        );
                    })}
                </div>
            )}

            {selected && (
                <div
                    className="sharing-management-modal-overlay"
                    onClick={closeModal}
                >
                    <div
                        className="sharing-management-modal"
                        onClick={(e) => e.stopPropagation()}
                    >
                        <div className="sharing-management-modal-header">
                            <div>
                <span className="sharing-management-eyebrow">
                  EXTERNAL BOOKING
                </span>
                                <h2>{selected.equipmentName}</h2>
                                <p>{selected.ownerInstitutionName}</p>
                            </div>

                            <button
                                className="sharing-modal-close"
                                onClick={closeModal}
                            >
                                ×
                            </button>
                        </div>

                        {loadingSchedule ? (
                            <p>Loading equipment availability...</p>
                        ) : (
                            <>
                                {schedule && (
                                    <div className="external-schedule-info">
                                        <h3>Equipment Schedule</h3>

                                        <p>
                                            Weekly external sharing limit:{" "}
                                            {schedule.weeklyExternalShareLimitMinutes ?? 0} minutes
                                        </p>

                                        <p>
                                            Weekly external usage:{" "}
                                            {schedule.weeklyExternalMinutesUsed ?? 0} minutes
                                        </p>

                                        <h4>Occupied Time Slots</h4>

                                        {schedule.occupiedSlots?.length > 0 ? (
                                            schedule.occupiedSlots.map((slot) => (
                                                <div
                                                    className="external-occupied-slot"
                                                    key={slot.slotId}
                                                >
                                                    <span>{slot.type}</span>
                                                    <span>
                            {new Date(slot.startTime).toLocaleString()}
                                                        {" – "}
                                                        {new Date(slot.endTime).toLocaleString()}
                          </span>
                                                </div>
                                            ))
                                        ) : (
                                            <p>No occupied slots in this schedule.</p>
                                        )}
                                    </div>
                                )}

                                {selected.userStatus?.hasActiveAgreement ? (
                                    <form onSubmit={submitBooking}>
                                        <div className="sharing-form-field">
                                            <label>Start Date and Time</label>
                                            <input
                                                type="datetime-local"
                                                value={form.startTime}
                                                onChange={(e) =>
                                                    setForm({
                                                        ...form,
                                                        startTime: e.target.value,
                                                    })
                                                }
                                                required
                                            />
                                        </div>

                                        <div className="sharing-form-field">
                                            <label>End Date and Time</label>
                                            <input
                                                type="datetime-local"
                                                value={form.endTime}
                                                onChange={(e) =>
                                                    setForm({
                                                        ...form,
                                                        endTime: e.target.value,
                                                    })
                                                }
                                                required
                                            />
                                        </div>

                                        <div className="sharing-form-field">
                                            <label>Purpose of Booking</label>
                                            <textarea
                                                rows="3"
                                                value={form.purpose}
                                                onChange={(e) =>
                                                    setForm({
                                                        ...form,
                                                        purpose: e.target.value,
                                                    })
                                                }
                                                placeholder="Explain why you need this equipment..."
                                                required
                                            />
                                        </div>

                                        <div className="sharing-management-modal-actions">
                                            <button
                                                type="button"
                                                className="sharing-secondary-btn"
                                                onClick={closeModal}
                                            >
                                                Cancel
                                            </button>

                                            <button
                                                type="submit"
                                                className="sharing-primary-btn"
                                                disabled={submitting}
                                            >
                                                {submitting
                                                    ? "Submitting..."
                                                    : "Submit Booking"}
                                            </button>
                                        </div>
                                    </form>
                                ) : (
                                    <div className="sharing-management-empty">
                                        <h3>Access Approval Required</h3>
                                        <p>
                                            You need an approved sharing agreement
                                            and active access grant before booking.
                                            Visit Resource Sharing to request access.
                                        </p>
                                    </div>
                                )}
                            </>
                        )}
                    </div>
                </div>
            )}
        </div>
    );
}
