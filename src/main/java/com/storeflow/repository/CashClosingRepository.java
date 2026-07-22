package com.storeflow.repository;

import com.storeflow.model.CashClosing;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence gateway for {@link CashClosing}. A Branch may have any number
 * of closings recorded for the same {@code closingDate} — see
 * {@link CashClosing}'s Javadoc for the immutable-history model.
 */
public interface CashClosingRepository extends JpaRepository<CashClosing, UUID> {

    /**
     * Finds every closing recorded for a single day within a Branch, most
     * recent first — used to build the full same-day history.
     *
     * @param branchId    the branch id to search by
     * @param closingDate the calendar day to search by
     * @return the matching closings, most recent first, possibly empty
     */
    List<CashClosing> findByBranchIdAndClosingDateOrderByClosedAtDesc(UUID branchId, LocalDate closingDate);

    /**
     * Finds the most recent closing recorded for a single day within a
     * Branch, if any — used by the cash-register report, which only ever
     * needs to show the latest state.
     *
     * @param branchId    the branch id to search by
     * @param closingDate the calendar day to search by
     * @return the latest matching closing, if any have been recorded
     */
    default Optional<CashClosing> findLatestByBranchIdAndClosingDate(UUID branchId, LocalDate closingDate) {
        List<CashClosing> closings = findByBranchIdAndClosingDateOrderByClosedAtDesc(branchId, closingDate);
        return closings.isEmpty() ? Optional.empty() : Optional.of(closings.get(0));
    }
}
