package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;

import org.springframework.stereotype.Service;

import com.hkcmc.yeonjije_reservation.reservation.domain.Reservation;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationRepository;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationStatus;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// 처리(승인·거절)나 취소 뒤 1년이 지난 예약의 개인정보를 파기한다 (2026-11-20 결정). 스케줄러가 매일 03:00에 부른다
@Slf4j
@Service
@RequiredArgsConstructor
public class PersonalInfoDestroyService {

    private static final EnumSet<ReservationStatus> HANDLED =
            EnumSet.of(ReservationStatus.APPROVED, ReservationStatus.REJECTED, ReservationStatus.CANCELED);

    private final ReservationRepository reservationRepository;
    private final PersonalInfoDestroyTransaction destroyTransaction;
    private final Clock clock;

    // 파기한 건수를 돌려준다. 한 건이 실패해도 나머지는 계속하고, 실패한 건은 다음 실행에서 다시 대상이 된다
    // 로그에는 id와 건수만 남긴다 (지우려는 개인정보를 로그에 옮겨 적지 않게)
    // 대상이 없어도 매일 요약 한 줄을 남긴다 (점검 7 M3): 이 줄이 없는 날은 파기가 돌지 않은 것 (스케줄 꺼짐 등)
    public int destroyExpired() {
        LocalDateTime now = LocalDateTime.now(clock);
        List<Long> candidates = reservationRepository.findPersonalInfoDestroyCandidateIds(HANDLED,
                now.minus(Reservation.PERSONAL_INFO_RETENTION));

        int destroyed = 0;
        int failed = 0;
        for (Long id : candidates) {
            try {
                if (destroyTransaction.destroy(id, now)) {
                    destroyed++;
                }
            } catch (RuntimeException e) {
                failed++;
                log.warn("개인정보 파기 실패 (다음 실행에서 다시 시도): reservationId={}, error={}", id, e.getClass().getName());
            }
        }
        // 건너뜀: 잠근 뒤 다시 보니 대상이 아님 (이용일이 아직이거나 그사이 이미 파기됨)
        int skipped = candidates.size() - destroyed - failed;
        if (failed > 0) {
            log.error("개인정보 파기: 대상 {}건, 파기 {}건, 건너뜀 {}건, 실패 {}건 - 실패한 건은 다음 날 03:00에 다시 시도",
                    candidates.size(), destroyed, skipped, failed);
        } else {
            log.info("개인정보 파기: 대상 {}건, 파기 {}건, 건너뜀 {}건", candidates.size(), destroyed, skipped);
        }
        warnUndated();
        return destroyed;
    }

    // 처리 완료인데 처리일·취소일이 둘 다 비어 있으면 기준일이 없어 영원히 파기되지 않는다 (점검 7 L8)
    // 지금 코드로는 생기지 않고 수동 SQL 등으로만 생긴다. 알 수 있게 건수만 남긴다 (README "개인정보 파기")
    private void warnUndated() {
        long undated = reservationRepository.countUndatedPersonalInfo(HANDLED);
        if (undated > 0) {
            log.warn("개인정보 파기: 처리일·취소일이 비어 파기할 수 없는 예약 {}건 - README '개인정보 파기' 확인", undated);
        }
    }
}
