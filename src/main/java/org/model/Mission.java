package org.model;

public class Mission {
    private final int id;
    private final String title;
    private final int[] briefIds;
    private final int[] agentIds;
    private int facilityId;
    private int missionRule;
    private boolean active;

    public static class MissionRuleId {
        public static final int[] IDS = { 1, 2 };

        public static final int MOSCOW = IDS[0];
        public static final int LONDON = IDS[1];

        public static final int MAXID = IDS.length; // Must be changed with addition of new ids

        public static boolean validateID(int id)
        {
            return (id <= MAXID) && (id > 0);
        }

        public static String getRuleName(int id)
        {
            switch (id)
            {
                case 1:
                    return "MOSCOW";
                case 2:
                    return "LONDON";
                default:
                    return null;
            }
        }
    }

    public Mission(int id, String title, int[] briefIds, int[] agentIds, int facilityId, int missionRule, boolean active) {
        if (id <= 0) {
            throw new IllegalArgumentException("Mision ID must be positive");
        }
        if (facilityId <= 0) {
            throw new IllegalArgumentException("Facility ID msut be positive");
        }

        this.id = id;
        this.title = title;


        this.briefIds = briefIds;
        this.agentIds = agentIds;
        this.facilityId = facilityId;
        this.setMissionRule(missionRule);
        this.active = active;
    }

    public int getId() {
        return id;
    }

    public String getTitle() {
        return this.title;
    }

    public int[] getBriefIds() {
        return this.briefIds;
    }

    public int[] getAgentIds() {
        return this.agentIds;
    }

    public String getBriefIdsAsString() {
        String out = "[ ";
        for (int i = 0; i < this.briefIds.length; i++)
        {
            out += this.briefIds[i];
            if (i < this.briefIds.length - 1) out += ", ";
        }
        return out + " ]";
    }

    public String getAgentIdsAsString() {
        String out = "[ ";
        for (int i = 0; i < this.agentIds.length; i++)
        {
            out += this.agentIds[i];
            if (i < this.agentIds.length - 1) out += ", ";
        }
        return out + " ]";
    }

    public int getFacilityId() {
        return facilityId;
    }

    public void setFacilityId(int facilityId) {
        if (facilityId <= 0) {
            throw new IllegalArgumentException("Facility ID must be positive");
        }

        this.facilityId = facilityId;
    }

    public void setMissionRule(int rule)
    {
        if (!MissionRuleId.validateID(rule)) {
            throw new IllegalArgumentException("RuleID must be defined");
        }

        this.missionRule = rule;
    }

    public int getMissionRule()
    {
        return this.missionRule;
    }

    public boolean isActive()
    {
        return this.active;
    }

    public void setActive(boolean active)
    {
        this.active = active;
    }
}
