package com.isletaayuda.backend.informes;

import jakarta.mail.MessagingException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;

@Service
public class InformeCorreoService {
    private final JavaMailSenderImpl smtp = new JavaMailSenderImpl();
    private final String remitente;
    private final boolean pruebas;
    private final boolean configurado;
    private final Deque<Intento> intentos = new ArrayDeque<>();
    private record Intento(String usuario, Instant fecha) {}

    public InformeCorreoService(@Value("${MAIL_HOST:}") String host, @Value("${MAIL_PORT:587}") String puerto,
            @Value("${MAIL_USERNAME:}") String cuenta, @Value("${MAIL_PASSWORD:}") String clave,
            @Value("${MAIL_FROM:}") String remitente, @Value("${MAIL_LOCAL_TEST:false}") String local) {
        this.remitente = remitente;
        pruebas = "true".equalsIgnoreCase(local) && "127.0.0.1".equals(host);
        int port = puerto.matches("[0-9]{1,5}") ? Integer.parseInt(puerto) : 0;
        configurado = !host.isBlank() && !remitente.isBlank() && port > 0 && port <= 65535
                && (pruebas || (!cuenta.isBlank() && !clave.isBlank()));
        smtp.setHost(host);
        smtp.setPort(port);
        var props = smtp.getJavaMailProperties();
        props.setProperty("mail.smtp.connectiontimeout", "5000");
        props.setProperty("mail.smtp.timeout", "10000");
        props.setProperty("mail.smtp.writetimeout", "10000");
        if (!pruebas) {
            smtp.setUsername(cuenta);
            smtp.setPassword(clave);
            props.setProperty("mail.smtp.auth", "true");
            props.setProperty("mail.smtp.ssl.checkserveridentity", "true");
            if (port == 465) {
                props.setProperty("mail.smtp.ssl.enable", "true");
            } else {
                props.setProperty("mail.smtp.starttls.enable", "true");
                props.setProperty("mail.smtp.starttls.required", "true");
            }
        }
    }

    public boolean enviar(String usuario, String email, byte[] pdf) {
        if (!configurado) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        limitar(usuario);
        try {
            var mensaje = smtp.createMimeMessage();
            var correo = new MimeMessageHelper(mensaje, true, "UTF-8");
            correo.setValidateAddresses(true);
            correo.setFrom(remitente);
            correo.setTo(email);
            correo.setSubject("Isleta Ayuda | Informe de recursos");
            correo.setText("Hola,\n\nAdjuntamos el informe de recursos solicitado en Isleta Ayuda.\n\nUn saludo,\nIsleta Ayuda");
            correo.addAttachment("informe-recursos-isleta-ayuda.pdf", new ByteArrayResource(pdf), "application/pdf");
            smtp.send(mensaje);
            return pruebas;
        } catch (MessagingException | MailException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "No se pudo enviar el informe");
        }
    }

    private synchronized void limitar(String usuario) {
        Instant ahora = Instant.now();
        intentos.removeIf(i -> !i.fecha().isAfter(ahora.minusSeconds(60)));
        if (intentos.size() >= 30 || intentos.stream().filter(i -> i.usuario().equals(usuario)).count() >= 3
                || intentos.stream().anyMatch(i -> i.usuario().equals(usuario) && i.fecha().isAfter(ahora.minusSeconds(5)))) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        }
        intentos.addLast(new Intento(usuario, ahora));
    }
}
