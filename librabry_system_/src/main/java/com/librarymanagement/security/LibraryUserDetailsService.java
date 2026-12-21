package com.librarymanagement.security;

import com.librarymanagement.library.LibraryRepository;
import com.librarymanagement.library.LibraryStatus;
import com.librarymanagement.users.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class LibraryUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final LibraryRepository libraryRepository;

    public LibraryUserDetailsService(UserRepository userRepository, LibraryRepository libraryRepository) {
        this.userRepository = userRepository;
        this.libraryRepository = libraryRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
        List<com.librarymanagement.users.User> matches =
                userRepository.findByEmailIgnoreCaseOrUsernameIgnoreCase(identifier, identifier);

        if (matches.size() != 1) {
            throw new UsernameNotFoundException("Invalid credentials");
        }

        var user = matches.getFirst();
        if (user.getLibraryId() != null
                && libraryRepository.findById(user.getLibraryId())
                .filter(library -> library.getStatus() == LibraryStatus.ACTIVE)
                .isEmpty()) {
            throw new UsernameNotFoundException("Invalid credentials");
        }
        return LibraryUserPrincipal.from(user);
    }
}
