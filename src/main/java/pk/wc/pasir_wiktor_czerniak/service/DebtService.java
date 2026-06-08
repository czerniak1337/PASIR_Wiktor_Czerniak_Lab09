package pk.wc.pasir_wiktor_czerniak.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pk.wc.pasir_wiktor_czerniak.dto.DebtDTO;
import pk.wc.pasir_wiktor_czerniak.dto.GroupTransactionDTO;
import pk.wc.pasir_wiktor_czerniak.model.Debt;
import pk.wc.pasir_wiktor_czerniak.model.Group;
import pk.wc.pasir_wiktor_czerniak.model.User;
import pk.wc.pasir_wiktor_czerniak.repository.DebtRepository;
import pk.wc.pasir_wiktor_czerniak.repository.GroupRepository;
import pk.wc.pasir_wiktor_czerniak.repository.UserRepository;
import pk.wc.pasir_wiktor_czerniak.repository.MembershipRepository;
import pk.wc.pasir_wiktor_czerniak.model.Membership;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DebtService {

    private final DebtRepository debtRepository;
    private final UserRepository userRepository;
    private final GroupRepository groupRepository;
    private final CurrentUserService currentUserService;
    private final MembershipRepository membershipRepository;


    public List<Debt> getGroupDebts(
            Long groupId
    ) {

        User currentUser =
                currentUserService.getCurrentUser();

        Membership membership =
                membershipRepository
                        .findByGroup_Id(
                                groupId
                        )
                        .stream()
                        .filter(m ->
                                m.getUser()
                                        .getId()
                                        .equals(
                                                currentUser.getId()
                                        )
                        )
                        .findFirst()
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Brak dostępu do grupy"
                                )
                        );

        return debtRepository
                .findByGroupId(
                        groupId
                )
                .stream()
                .filter(debt ->
                        !debt.getCreatedAt()
                                .isBefore(
                                        membership.getJoinedAt()
                                )
                )
                .toList();
    }
    public Debt createDebt(
            DebtDTO dto
    ) {

        User debtor =
                userRepository.findById(
                        dto.getDebtorId()
                ).orElseThrow();

        User creditor =
                userRepository.findById(
                        dto.getCreditorId()
                ).orElseThrow();

        Group group =
                groupRepository.findById(
                        dto.getGroupId()
                ).orElseThrow();

        if (group.getOwner() == null) {
            throw new RuntimeException(
                    "Grupa nie ma właściciela"
            );
        }

        User currentUser =
                currentUserService.getCurrentUser();

        boolean isOwner =
                group.getOwner()
                        .getId()
                        .equals(
                                currentUser.getId()
                        );

        boolean isParticipant =
                debtor.getId().equals(
                        currentUser.getId()
                )
                        ||
                        creditor.getId().equals(
                                currentUser.getId()
                        );

        if (
                !isOwner
                        &&
                        !isParticipant
        ) {
            throw new RuntimeException(
                    "Mozesz tworzyc tylko wlasne dlugi"
            );
        }

        if (
                debtor.getId().equals(
                        creditor.getId()
                )
        ) {
            throw new RuntimeException(
                    "Nie mozna utworzyc dlugu do samego siebie"
            );
        }

        if (
                !membershipRepository
                        .existsByGroup_IdAndUser_Id(
                                group.getId(),
                                debtor.getId()
                        )
        ) {
            throw new RuntimeException(
                    "Dluznik nie nalezy do grupy"
            );
        }

        if (
                !membershipRepository
                        .existsByGroup_IdAndUser_Id(
                                group.getId(),
                                creditor.getId()
                        )
        ) {
            throw new RuntimeException(
                    "Wierzyciel nie nalezy do grupy"
            );
        }

        Debt debt = new Debt();

        debt.setAmount(
                dto.getAmount()
        );

        debt.setTitle(
                dto.getTitle()
        );

        debt.setDebtor(
                debtor
        );

        debt.setCreditor(
                creditor
        );

        debt.setGroup(
                group
        );

        return debtRepository.save(
                debt
        );
    }

    public Debt addGroupTransaction(
            GroupTransactionDTO dto
    ) {

        Group group =
                groupRepository.findById(
                        dto.getGroupId()
                ).orElseThrow();

        User currentUser =
                currentUserService.getCurrentUser();

        List<Membership> members =
                membershipRepository.findByGroup_Id(
                        group.getId()
                );

        Debt firstDebt = null;

        for (Membership membership : members) {

            User member =
                    membership.getUser();

            if (
                    member.getId().equals(
                            currentUser.getId()
                    )
            ) {
                continue;
            }

            Debt debt = new Debt();

            debt.setTitle(
                    dto.getTitle()
            );

            debt.setAmount(
                    dto.getAmount()
            );

            debt.setGroup(
                    group
            );

            if (
                    "INCOME".equals(
                            dto.getType()
                    )
            ) {

                debt.setDebtor(
                        currentUser
                );

                debt.setCreditor(
                        member
                );

            } else {

                debt.setDebtor(
                        member
                );

                debt.setCreditor(
                        currentUser
                );
            }

            Debt savedDebt =
                    debtRepository.save(
                            debt
                    );

            if (firstDebt == null) {
                firstDebt = savedDebt;
            }
        }

        return firstDebt;
    }
    public void deleteDebt(
            Long debtId
    ) {

        Debt debt =
                debtRepository.findById(
                        debtId
                ).orElseThrow();

        User currentUser =
                currentUserService.getCurrentUser();

        boolean isOwner =
                debt.getGroup()
                        .getOwner()
                        .getId()
                        .equals(
                                currentUser.getId()
                        );

        boolean isDebtor =
                debt.getDebtor()
                        .getId()
                        .equals(
                                currentUser.getId()
                        );

        boolean isCreditor =
                debt.getCreditor()
                        .getId()
                        .equals(
                                currentUser.getId()
                        );

        if (
                !isOwner
                        && !isDebtor
                        && !isCreditor
        ) {
            throw new RuntimeException(
                    "Brak uprawnien do usuniecia dlugu"
            );
        }

        debtRepository.delete(
                debt
        );
    }
}