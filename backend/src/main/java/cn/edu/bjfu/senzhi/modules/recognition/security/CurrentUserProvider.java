package cn.edu.bjfu.senzhi.modules.recognition.security;

import java.util.Optional;

public interface CurrentUserProvider {

    CurrentUser currentUser();

    Optional<CurrentUser> optionalCurrentUser();
}
