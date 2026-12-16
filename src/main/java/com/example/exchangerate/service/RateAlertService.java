package com.example.exchangerate.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import com.example.exchangerate.entity.AlertStatus;
import com.example.exchangerate.entity.Currency;
import com.example.exchangerate.entity.RateAlert;
import com.example.exchangerate.repository.CurrencyRepository;
import com.example.exchangerate.repository.RateAlertRepository;
import com.example.exchangerate.repository.AlertNotificationRepository;

@Service
public class RateAlertService {

    @Autowired
    private RateAlertRepository rateAlertRepository;

    @Autowired
    private AlertNotificationRepository alertNotificationRepository;

    @Autowired
    private CurrencyRepository currencyRepository;

    // D1: safe saving
    public String save(RateAlert rateAlert, com.example.exchangerate.entity.Subscriber currentUser) {
        if (currentUser == null) {
            return "Subscriber is required";
        }
        rateAlert.setSubscriber(currentUser);
        if (rateAlert.getExpiryDate() == null) {
            rateAlert.setExpiryDate(LocalDate.now().plusDays(30));
        }
        if (rateAlert.getCurrencyPair() == null || rateAlert.getCurrencyPair().isBlank()) {
            return "Currency pair is required";
        }
        String currencyPair = rateAlert.getCurrencyPair().trim().toUpperCase(java.util.Locale.ROOT);
        if (!isActiveCurrencyPair(currencyPair)) {
            return "Currency pair is unknown or inactive";
        }
        rateAlert.setCurrencyPair(currencyPair);
        if (!Double.isFinite(rateAlert.getTargetRate()) || rateAlert.getTargetRate() <= 0) {
            return "Target rate must be a positive number";
        }
        if (rateAlert.getDirection() == null
                || (!rateAlert.getDirection().equalsIgnoreCase("ABOVE")
                && !rateAlert.getDirection().equalsIgnoreCase("BELOW"))) {
            return "Direction must be ABOVE or BELOW";
        }
        if (rateAlert.getNotificationChannel() == null
                || (!rateAlert.getNotificationChannel().equalsIgnoreCase("EMAIL")
                && !rateAlert.getNotificationChannel().equalsIgnoreCase("SMS"))) {
            return "Notification channel must be email or SMS";
        }
        if (rateAlert.getNotificationChannel().equalsIgnoreCase("SMS")
                && (rateAlert.getSubscriber().getPhoneNumber() == null
                || rateAlert.getSubscriber().getPhoneNumber().isBlank())) {
            return "Phone number is required for SMS alerts";
        }
        String direction = rateAlert.getDirection().toUpperCase(java.util.Locale.ROOT);
        rateAlert.setDirection(direction);
        String channel = rateAlert.getNotificationChannel().toUpperCase(java.util.Locale.ROOT);
        rateAlert.setNotificationChannel(channel);
        if (rateAlertRepository.existsActiveDuplicate(
                currentUser.getId(), currencyPair, rateAlert.getTargetRate(), direction)) {
            return "An active alert with this pair, target rate, and direction already exists";
        }
        // Rule 1: the date cannot be before today
        if (rateAlert.getExpiryDate() != null && rateAlert.getExpiryDate().isBefore(LocalDate.now())) {
            return "Rate alert date cannot be in the past";
        }
        // Check analyst availability only when an analyst has been assigned.
        if (rateAlert.getAnalyst() != null) {
            boolean busy = rateAlertRepository.existsByAnalystAndExpiryDateAndStatusNot(
                    rateAlert.getAnalyst().getId(), rateAlert.getExpiryDate(), AlertStatus.DEACTIVATED);
            if (busy) {
                return "Analyst already has a rate alert expiring on that date";
            }
        }
        // Rule 3: a new rate alert always starts as ACTIVE, whatever the JSON says
        rateAlert.setStatus(AlertStatus.ACTIVE);
        rateAlertRepository.save(rateAlert);
        return "Rate alert saved successfully";
    }

    // Return all rate alerts
    public List<RateAlert> getAll(UUID subscriberId) {
        return rateAlertRepository.findBySubscriberId(subscriberId);
    }

    // Return one rate alert, or an empty Optional if the id is unknown
    public Optional<RateAlert> getById(UUID id, UUID subscriberId) {
        return rateAlertRepository.findOwnedById(id, subscriberId);
    }

    // Users may edit only the rate and direction on their own active alerts.
    public String update(UUID id, RateAlert newData, UUID subscriberId) {
        Optional<RateAlert> found = rateAlertRepository.findOwnedById(id, subscriberId);
        if (found.isEmpty()) {
            return "The rate alert with that id does not exist";
        }
        RateAlert rateAlert = found.get();
        if (rateAlert.getStatus() != AlertStatus.ACTIVE) {
            return "Only active alerts can be edited";
        }
        if ("SMS".equalsIgnoreCase(rateAlert.getNotificationChannel())
                && (rateAlert.getSubscriber() == null
                || rateAlert.getSubscriber().getPhoneNumber() == null
                || rateAlert.getSubscriber().getPhoneNumber().isBlank())) {
            return "Phone number is required for SMS alerts";
        }
        if (!Double.isFinite(newData.getTargetRate()) || newData.getTargetRate() <= 0) {
            return "Target rate must be a positive number";
        }
        if (newData.getDirection() == null
                || (!newData.getDirection().equalsIgnoreCase("ABOVE")
                && !newData.getDirection().equalsIgnoreCase("BELOW"))) {
            return "Direction must be ABOVE or BELOW";
        }
        if (!isActiveCurrencyPair(rateAlert.getCurrencyPair())) {
            return "Currency pair is unknown or inactive";
        }
        String direction = newData.getDirection().toUpperCase(java.util.Locale.ROOT);
        if (rateAlertRepository.existsOtherActiveDuplicate(
                subscriberId, rateAlert.getCurrencyPair(), newData.getTargetRate(), direction, id)) {
            return "An active alert with this pair, target rate, and direction already exists";
        }
        rateAlert.setTargetRate(newData.getTargetRate());
        rateAlert.setDirection(direction);
        rateAlertRepository.save(rateAlert);
        return "Rate alert updated successfully";
    }

    private boolean isActiveCurrencyPair(String currencyPair) {
        return currencyRepository.findByNameIgnoreCase(currencyPair).stream()
                .anyMatch(Currency::isActive);
    }

    public String delete(UUID id, UUID subscriberId) {
        Optional<RateAlert> found = rateAlertRepository.findOwnedById(id, subscriberId);
        if (found.isEmpty()) {
            return "The rate alert with that id does not exist";
        }
        alertNotificationRepository.findByRateAlertId(id).forEach(alertNotificationRepository::delete);
        rateAlertRepository.deleteById(id);
        return "Rate alert deleted successfully";
    }

    // B2: rate alerts in one status, earliest expiry date first
    public List<RateAlert> getByStatus(AlertStatus status, UUID subscriberId) {
        return rateAlertRepository.findBySubscriberId(subscriberId).stream()
                .filter(alert -> alert.getStatus() == status)
                .sorted(java.util.Comparator.comparing(RateAlert::getExpiryDate))
                .toList();
    }

    // B3: rate alerts between two dates (both included)
    public List<RateAlert> getBetween(LocalDate start, LocalDate end, UUID subscriberId) {
        return rateAlertRepository.findBySubscriberId(subscriberId).stream()
                .filter(alert -> alert.getExpiryDate() != null
                        && !alert.getExpiryDate().isBefore(start)
                        && !alert.getExpiryDate().isAfter(end))
                .sorted(java.util.Comparator.comparing(RateAlert::getExpiryDate))
                .toList();
    }

    // D2: status flow
    public String updateStatus(UUID id, AlertStatus newStatus, UUID subscriberId) {
        Optional<RateAlert> found = rateAlertRepository.findOwnedById(id, subscriberId);
        if (found.isEmpty()) {
            return "The rate alert with that id does not exist";
        }
        RateAlert rateAlert = found.get();
        AlertStatus current = rateAlert.getStatus();

        boolean allowed = false;
        if (current == AlertStatus.ACTIVE) {
            if (newStatus == AlertStatus.TRIGGERED || newStatus == AlertStatus.DEACTIVATED) {
                allowed = true;
            }
            if (newStatus == AlertStatus.PAUSED) {
                allowed = true;
            }
        }
        if (current == AlertStatus.PAUSED) {
            if (newStatus == AlertStatus.ACTIVE) {
                allowed = true;
            }
        }
        if (current == AlertStatus.TRIGGERED) {
            if (newStatus == AlertStatus.NOTIFIED || newStatus == AlertStatus.DEACTIVATED) {
                allowed = true;
            }
        }
        // NOTIFIED and DEACTIVATED are final, so they never become allowed

        if (!allowed) {
            return "Cannot change status from " + current + " to " + newStatus;
        }
        rateAlert.setStatus(newStatus);
        rateAlertRepository.save(rateAlert);
        return "Rate alert status updated successfully";
    }

    // F1: how many rate alerts in each status
    public List<Object[]> getStatsByStatus(UUID subscriberId) {
        List<RateAlert> alerts = rateAlertRepository.findBySubscriberId(subscriberId);
        List<Object[]> report = new java.util.ArrayList<>();
        for (AlertStatus status : AlertStatus.values()) {
            long count = alerts.stream().filter(alert -> alert.getStatus() == status).count();
            if (count > 0) {
                report.add(new Object[] { status, count });
            }
        }
        return report;
    }

    // F2: deactivate every rate alert of an analyst on a date (except NOTIFIED ones)
    public String cancelDay(UUID analystId, LocalDate date) {
        List<RateAlert> alerts = rateAlertRepository.findByAnalystId(analystId).stream()
                .filter(alert -> alert.getExpiryDate().equals(date)
                        && alert.getStatus() != AlertStatus.NOTIFIED)
                .toList();
        alerts.forEach(alert -> alert.setStatus(AlertStatus.DEACTIVATED));
        rateAlertRepository.saveAll(alerts);
        return alerts.size() + " rate alerts cancelled for analyst " + analystId + " on " + date;
    }

    // Rate alerts page by page
    public Page<RateAlert> getPage(Pageable pageable, UUID subscriberId) {
        List<RateAlert> alerts = rateAlertRepository.findBySubscriberId(subscriberId);
        org.springframework.data.domain.Sort sort = pageable.getSort();
        if (sort.isSorted()) {
            java.util.Comparator<RateAlert> comparator = null;
            for (org.springframework.data.domain.Sort.Order order : sort) {
                java.util.Comparator<RateAlert> next = switch (order.getProperty()) {
                    case "expiryDate" -> java.util.Comparator.comparing(
                            RateAlert::getExpiryDate, java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder()));
                    case "targetRate" -> java.util.Comparator.comparingDouble(RateAlert::getTargetRate);
                    case "currencyPair" -> java.util.Comparator.comparing(
                            RateAlert::getCurrencyPair, java.util.Comparator.nullsLast(String::compareTo));
                    default -> throw new IllegalArgumentException("Unsupported alert sort field: " + order.getProperty());
                };
                if (order.isDescending()) {
                    next = next.reversed();
                }
                comparator = comparator == null ? next : comparator.thenComparing(next);
            }
            alerts.sort(comparator);
        }
        int start = (int) Math.min(pageable.getOffset(), alerts.size());
        int end = Math.min(start + pageable.getPageSize(), alerts.size());
        return new PageImpl<>(alerts.subList(start, end), pageable, alerts.size());
    }
}
