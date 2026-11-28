package cl.losmaestros.users.config;

import cl.losmaestros.users.model.User;
import cl.losmaestros.users.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer /*implements CommandLineRunner*/{
    /*private final UserRepository userRepository;

    @Override
    public void run(String... args) throws Exception{
        if(userRepository.count()>0){
            log.info(">>>DataInititalizer: La BD ya tiene datos, se omite la carga inicial.");
            return;
        }
        log.info(">>> DataInitializer: BD vacia detectada, insertando datos de prueba...");
        userRepository.save(new User("12121212-2","Cliente987","Usuario","cliente@correo.com","967356373","Activo"));
        userRepository.save(new User("12332145-6","Admin987","Admin","admin@losmaestros.cl","952784672","Activo"));
        userRepository.save(new User("98732165-3","Vendedor987","Vendedor","vendedor@losmaestros.cl","973482831","Activo"));
        log.info(">>> DataInitializer: Usuarios insertados correctamente");
    }*/
}
