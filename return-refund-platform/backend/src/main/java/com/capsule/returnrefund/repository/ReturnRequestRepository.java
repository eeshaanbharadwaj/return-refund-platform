package com.capsule.returnrefund.repository;

import com.capsule.returnrefund.model.ReturnRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repository (data-access) layer.
 *
 * By extending JpaRepository we get a full set of database methods for free:
 *   - save()      -> insert or update
 *   - findAll()   -> get every row
 *   - findById()  -> get one row by primary key
 *   - deleteById()-> remove a row
 *
 * We don't have to write any SQL — Spring Data JPA generates it for us.
 * <ReturnRequest, Long> means: this repo manages ReturnRequest rows whose id is a Long.
 */
@Repository
public interface ReturnRequestRepository extends JpaRepository<ReturnRequest, Long> {
}
