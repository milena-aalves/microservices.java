package br.edu.atitus.currency_service.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Set;

@Service
public class BusinessDayService {
    
    private static final Logger log = LoggerFactory.getLogger(BusinessDayService.class);
    private static final DateTimeFormatter BCB_DATE_FORMAT = DateTimeFormatter.ofPattern("MM-dd-yyyy");
    
    private static final Set<LocalDate> FERIADOS_2025 = Set.of(
        LocalDate.of(2025, 1, 1),
        LocalDate.of(2025, 2, 17),
        LocalDate.of(2025, 2, 18),
        LocalDate.of(2025, 4, 18),
        LocalDate.of(2025, 4, 21),
        LocalDate.of(2025, 5, 1),
        LocalDate.of(2025, 9, 7),
        LocalDate.of(2025, 10, 12),
        LocalDate.of(2025, 11, 2),
        LocalDate.of(2025, 11, 15),
        LocalDate.of(2025, 12, 25)
    );
    
    @Cacheable(value = "business-days", key = "#targetDate")
    public LocalDate findLastBusinessDay(LocalDate targetDate) {
        log.info("Buscando último dia útil antes de: {}", targetDate);
        
        LocalDate currentDate = targetDate;
        int attempts = 0;
        final int MAX_ATTEMPTS = 10;
        
        while (attempts < MAX_ATTEMPTS) {
            if (isBusinessDay(currentDate)) {
                log.info("Último dia útil encontrado: {}", currentDate);
                return currentDate;
            }
            
            currentDate = currentDate.minusDays(1);
            attempts++;
        }
        
        log.warn("Não foi possível encontrar dia útil após {} tentativas. Usando data: {}", 
                MAX_ATTEMPTS, currentDate);
        return currentDate;
    }
    
    public LocalDate findLastBusinessDay() {
        return findLastBusinessDay(LocalDate.now());
    }
    
    public boolean isBusinessDay(LocalDate date) {
        if (isWeekend(date)) {
            return false;
        }
        
        if (isHoliday(date)) {
            return false;
        }
        
        return true;
    }
    
    private boolean isWeekend(LocalDate date) {
        DayOfWeek dayOfWeek = date.getDayOfWeek();
        return dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY;
    }
    
    private boolean isHoliday(LocalDate date) {
        return FERIADOS_2025.contains(date);
    }
    
    public String formatDateForBCB(LocalDate date) {
        return date.format(BCB_DATE_FORMAT);
    }
    
    public LocalDate findLastBusinessDayWithData(int maxDaysBack) {
        LocalDate startDate = LocalDate.now();
        
        for (int i = 0; i < maxDaysBack; i++) {
            LocalDate businessDay = findLastBusinessDay(startDate.minusDays(i));
            
            if (businessDay != null) {
                return businessDay;
            }
        }
        
        return findLastBusinessDay();
    }
    
    public String getDateInfo(LocalDate date) {
        StringBuilder info = new StringBuilder();
        info.append("Data: ").append(date);
        info.append(" | Dia da semana: ").append(date.getDayOfWeek().getDisplayName(
            java.time.format.TextStyle.FULL, 
            java.util.Locale.forLanguageTag("pt-BR")
        ));
        info.append(" | É dia útil: ").append(isBusinessDay(date) ? "Sim" : "Não");
        
        if (isWeekend(date)) {
            info.append(" | Motivo: Fim de semana");
        } else if (isHoliday(date)) {
            info.append(" | Motivo: Feriado");
        }
        
        return info.toString();
    }
}
