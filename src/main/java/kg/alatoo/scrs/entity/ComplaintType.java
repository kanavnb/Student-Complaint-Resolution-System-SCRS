package kg.alatoo.scrs.entity;

public enum ComplaintType {
    ACADEMIC,
    FACILITY,
    ADMINISTRATION,
    IT;

    /** Department type a complaint of this type is routed to when the student does not pick one. */
    public DepartmentType defaultDepartmentType() {
        return DepartmentType.valueOf(name());
    }
}
