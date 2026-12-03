package com.hkcmc.yeonjije_reservation.admin.domain;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AdminRepository extends JpaRepository<Admin, Long> {

    // 삭제된 관리자(deleted_at 있음)는 없는 아이디와 똑같이 취급한다
    Optional<Admin> findByLoginIdAndDeletedAtIsNull(String loginId);

    // 세션의 관리자가 그사이 삭제됐으면 없는 것으로 본다 (승인·거절 처리자)
    Optional<Admin> findByIdAndDeletedAtIsNull(Long id);

    // 세션은 남아 있어도 관리자가 삭제됐으면 관리자 API를 막는다 (인증 인터셉터, 요청마다)
    boolean existsByIdAndDeletedAtIsNull(Long id);

    // 신청 즉시 승인 요청 메일을 받는 관리자 전원 (삭제된 관리자 제외)
    List<Admin> findAllByDeletedAtIsNull();

    // 서버 시작 때 남은 관리자 수 확인 (ActiveAdminStartupCheck)
    long countByDeletedAtIsNull();
}
