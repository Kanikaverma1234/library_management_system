package com.librarymanagement.library;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "libraries")
public class Library {

    @Id
    private UUID id;

    @Column(name = "library_code", nullable = false, unique = true, length = 50)
    private String libraryCode;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(columnDefinition = "text")
    private String address;

    @Column(name = "contact_number", length = 30)
    private String contactNumber;

    @Column(length = 255)
    private String email;

    @Column(name = "opening_time")
    private LocalTime openingTime;

    @Column(name = "closing_time")
    private LocalTime closingTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private LibraryStatus status;

    @Column(nullable = false, length = 64)
    private String timezone;

    @Column(name = "registration_date", insertable = false, updatable = false)
    private LocalDateTime registrationDate;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    protected Library() {
    }

    public static Library create(
            String libraryCode,
            String name,
            String address,
            String contactNumber,
            String email,
            LocalTime openingTime,
            LocalTime closingTime,
            String timezone
    ) {
        Library library = new Library();
        library.id = UUID.randomUUID();
        library.libraryCode = libraryCode;
        library.name = name;
        library.address = address;
        library.contactNumber = contactNumber;
        library.email = email;
        library.openingTime = openingTime;
        library.closingTime = closingTime;
        library.status = LibraryStatus.ACTIVE;
        library.timezone = timezone;
        return library;
    }

    public void update(
            String name,
            String address,
            String contactNumber,
            String email,
            LocalTime openingTime,
            LocalTime closingTime,
            String timezone
    ) {
        this.name = name;
        this.address = address;
        this.contactNumber = contactNumber;
        this.email = email;
        this.openingTime = openingTime;
        this.closingTime = closingTime;
        this.timezone = timezone;
    }

    public void deactivate() {
        status = LibraryStatus.INACTIVE;
    }

    public UUID getId() { return id; }
    public String getLibraryCode() { return libraryCode; }
    public String getName() { return name; }
    public String getAddress() { return address; }
    public String getContactNumber() { return contactNumber; }
    public String getEmail() { return email; }
    public LocalTime getOpeningTime() { return openingTime; }
    public LocalTime getClosingTime() { return closingTime; }
    public LibraryStatus getStatus() { return status; }
    public String getTimezone() { return timezone; }
}
