#!/usr/bin/env python3
"""Reproduce every epic size, milestone sum and forecast date in 04-epics.md and 03-milestones.md.

Rule (04-epics.md section 2): epic size = sum of its story sizes + sum of its platform (P) technical items.
A technical item counted inside a story is not added again. S/M/L ranges are added without narrowing.
Forecast (04-epics.md section 2.1): working day = ceil(cumulative ideal days / T + calendar adds),
day 1 = 2026-12-22, Monday to Friday, with 2026-12-25 and 2027-01-01 off.
Run from docs/plan: python3 -I tools/sizes.py  (no arguments, no network; no file access until TE-163 (E-02)
creates docs/plan/accepted-units.csv, and TE-163 then updates this header and the reproduce row in 04 together).
E-34 (M4) and E-35 (Later) are unsized placeholders and are not listed.
"""
import datetime
import math

UNIT = {"S": (0.25, 0.4, 0.5), "M": (0.5, 1.0, 1.5), "L": (1.5, 2.25, 3.0)}  # low, mid, high ideal days

# epic: (milestone, "story:size ...", "platform TE:size ...")
EPICS = {
    "E-01": ("M0", "", "TE-01:M TE-02:S TE-03:S TE-04:S TE-05:M TE-06:M TE-119:M TE-120:S TE-121:M TE-122:S TE-124:S TE-154:M TE-156:S TE-157:M TE-158:M TE-165:M"),
    "E-02": ("M0", "", "TE-07:L TE-08:M TE-09:M TE-10:M TE-11:S TE-74:S TE-79:M TE-80:S TE-123:S TE-125:M TE-126:M TE-127:S TE-128:M TE-129:M TE-130:M TE-131:S TE-132:S TE-155:L TE-160:M TE-163:S"),
    "E-19": ("M0", "", "TE-81:S TE-133:S"),
    "E-43": ("M1", "", "TE-166:M TE-167:M TE-168:L TE-169:L TE-170:S"),
    "E-03": ("M1", "US-001:M US-003:M US-004:M US-005:M US-006:M US-007:L US-009:M", "TE-12:L TE-14:M"),
    "E-04": ("M1", "US-010:M US-011:L US-012:S US-228:M", "TE-20:M TE-23:S"),
    "E-15": ("M1", "US-071:M US-072:S", "TE-46:M TE-49:M"),
    "E-05": ("M1", "US-013:L US-014:M US-015:M US-016:M", "TE-24:L TE-25:M TE-26:M TE-29:M"),
    "E-06": ("M1", "US-017:L US-018:M US-019:S US-195:M", "TE-30:M"),
    "E-11": ("M1", "US-044:M US-045:M US-046:S US-047:S", ""),
    "E-07": ("M1", "US-020:L US-021:M US-022:L US-023:M US-024:L US-134:L US-140:M", "TE-33:L TE-35:M"),
    "E-10": ("M1", "US-041:L US-042:M US-043:M", "TE-38:M TE-40:S"),
    "E-08": ("M1", "US-027:L US-028:M US-029:M US-030:M US-031:M", ""),
    "E-09": ("M1", "US-034:L US-035:L US-036:M US-037:M US-038:M US-039:S US-040:S US-119:M US-129:S US-135:S", "TE-50:M"),
    "E-12": ("M1", "US-049:M US-050:S US-051:M US-052:M US-053:S US-136:L", ""),
    "E-13": ("M1", "US-054:L US-055:M US-056:S US-057:L US-058:S", "TE-57:M"),
    "E-14": ("M1", "US-026:S US-059:M US-060:L US-061:L US-062:M US-063:M US-064:M US-065:M US-066:M US-067:S US-068:S US-141:M", "TE-140:M"),
    "E-17": ("M1", "", "TE-71:L TE-72:M TE-73:S TE-152:S"),
    "E-16": ("M1", "US-073:M US-074:S US-075:M US-076:M US-077:S", "TE-78:S TE-162:S"),
    "E-18": ("M1", "US-078:M US-079:S US-080:S US-081:M US-082:S US-210:M US-211:S US-240:L", ""),
    "E-20": ("M2", "US-083:L US-084:M US-085:M US-086:S", ""),
    "E-21": ("M2", "US-087:M US-088:M US-089:M US-090:M US-091:M", ""),
    "E-22": ("M2", "US-092:M", ""),
    "E-23": ("M2", "US-093:S US-094:S US-095:M US-096:M US-097:M US-098:S US-099:M US-142:M US-149:M", ""),
    "E-25": ("M2", "US-002:M US-008:M US-100:M US-101:M", "TE-95:M"),
    "E-38": ("M2", "US-102:M", ""),
    "E-39": ("M2", "US-025:M US-032:L US-033:S US-048:S US-069:M US-070:M US-139:L US-143:M US-144:S US-146:M US-150:M US-151:M US-152:M US-153:M", "TE-176:L TE-177:L"),
    "E-42": ("M2", "US-145:M US-147:M US-148:M", "TE-178:M"),
    "E-36": ("M2", "US-125:M US-126:M US-130:M US-131:M US-132:M US-133:M US-137:M US-138:M", "TE-175:M"),
    "E-44": ("M2", "US-155:M US-156:S US-157:S US-158:S US-159:M US-160:M US-161:S US-162:S US-163:S US-164:S US-165:S "
                   "US-166:S US-167:M US-168:S US-169:S US-170:M US-171:S US-172:S US-173:S US-174:M US-175:S US-176:M "
                   "US-177:M US-178:L US-179:S US-180:M US-181:M US-182:S "
                   "US-183:S US-184:M US-185:S US-186:S US-187:S "
                   "US-188:M US-189:S US-190:M US-191:M US-192:M US-193:S US-194:M US-196:M US-197:S "
                   "US-198:M US-199:M US-200:S US-201:S US-204:S "
                   "US-205:M US-206:S US-207:M US-208:S US-209:S "
                   "US-214:M US-215:S US-216:M US-217:S US-218:M US-219:M US-220:M US-221:M US-222:M US-223:S US-224:S US-225:S US-226:M US-227:S US-229:M US-230:M US-231:M", "TE-204:M TE-205:M TE-206:S TE-213:M TE-214:M TE-215:M"),
    "E-27": ("M3", "US-107:M US-108:M US-109:S US-110:M US-212:L US-213:M", "TE-98:S TE-100:M"),
    "E-28": ("M3", "", "TE-102:S TE-103:S TE-104:M TE-138:S TE-153:S"),
    "E-26": ("M3", "US-105:M US-106:M", ""),
    "E-29": ("M3", "US-111:M US-112:L", ""),
    "E-30": ("M3", "US-113:S", ""),
    "E-31": ("M3", "US-114:M US-115:M US-116:M US-117:S US-154:M US-202:M US-203:M", ""),
    "E-24": ("M3", "US-103:M", ""),
    "E-37": ("M3", "US-104:L", ""),
    "E-32": ("Later", "US-120:S US-121:S", ""),
    "E-33": ("Later", "US-122:L US-123:L", ""),
    "E-40": ("Later", "US-118:M", ""),
    "E-41": ("Later", "US-127:M US-128:M", ""),
}

# Spike time boxes per milestone (06-spikes-raid.md section 1.1)
SPIKES = {"M0": 10.75, "M1": 7.25, "M2": 10.0, "M3": 4.0}
# Owner-attention calendar adds in working days (04-epics.md section 6): acceptance demo 0.25 per milestone,
# release gate 0.5 per release (M1-M3), device soaks 1.0 (M1), developer-verification wait 5 working days (M3)
CAL_ADD = {"M0": 0.25, "M1": 1.75, "M2": 0.75, "M3": 5.75}
# Ideal days delivered per working day: an ASSUMPTION until T_M0 is measured at M0 exit (04-epics.md section 2.1)
T = {"slow": 1.0, "mid": 1.25, "fast": 1.5}
HOLIDAYS = {datetime.date(2026, 12, 25), datetime.date(2027, 1, 1)}
DAY1 = datetime.date(2026, 12, 22)
MILESTONES = ("M0", "M1", "M2", "M3")


def size_of(items):
    """Sum low, mid and high ideal days of 'ID:size' tokens."""
    tokens = [t.split(":")[1] for t in items.split()]
    return [sum(UNIT[s][i] for s in tokens) for i in range(3)]


def working_day(n):
    """Return the calendar date of working day n (n >= 1)."""
    day, count = DAY1, 0
    while True:
        if day.weekday() < 5 and day not in HOLIDAYS:
            count += 1
            if count == n:
                return day
        day += datetime.timedelta(days=1)


def main():
    sums = {}
    for epic, (milestone, stories, tes) in EPICS.items():
        s, t = size_of(stories), size_of(tes)
        size = [s[i] + t[i] for i in range(3)]
        print(f"{epic} {milestone} {size[0]:g} - {size[2]:g} (mid {size[1]:g})")
        acc = sums.setdefault(milestone, [0.0, 0.0, 0.0])
        for i in range(3):
            acc[i] += size[i]
    cum, cal = [0.0, 0.0, 0.0], 0.0
    for m in MILESTONES:
        e = sums[m]
        cum = [cum[i] + e[i] + SPIKES[m] for i in range(3)]
        cal += CAL_ADD[m]
        fast = working_day(math.ceil(round(cum[0] / T["fast"] + cal, 2)))
        mid = working_day(math.ceil(round(cum[1] / T["mid"] + cal, 2)))
        slow = working_day(math.ceil(round(cum[2] / T["slow"] + cal, 2)))
        print(f"{m}: epics {e[0]:g} / {e[1]:.2f} / {e[2]:g}; cumulative incl. spikes {cum[0]:g} / {cum[1]:.2f} / "
              f"{cum[2]:g}; calendar adds {cal:g}; dates fast {fast}, forecast {mid}, slow {slow}")
    later = sums["Later"]
    print(f"Later (not dated): {later[0]:g} / {later[1]:.2f} / {later[2]:g}")


if __name__ == "__main__":
    main()
