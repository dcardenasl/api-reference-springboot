package com.dcardenasl.apireference.user;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {

    /** Matches the unique index on {@code lower(email)}. */
    @Query("select u from User u where lower(u.email) = lower(:email)")
    Optional<User> findByEmailIgnoreCase(@Param("email") String email);

    /**
     * The active admins, locked in a fixed order so that concurrent demotions serialize, not deadlock. It is FOR NO KEY
     * UPDATE, not FOR UPDATE: inserting a refresh token takes FOR KEY SHARE on its user row, which FOR UPDATE would
     * conflict with (an admin refreshing while being demoted would deadlock) and FOR NO KEY UPDATE does not.
     */
    @Query(
            value = "select * from users where role = 'admin' and active = true order by id for no key update",
            nativeQuery = true)
    List<User> lockActiveAdmins();
}
