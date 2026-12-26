#!/usr/bin/env python3
"""Summarize real-world benchmark RESULT lines into a Tenon vs Spring Boot 4 comparison table."""
import re
import statistics
import sys

def parse(paths):
    rounds = []
    stack = scenario = None
    for path in paths:
        cur = []
        for line in open(path, encoding='utf-8', errors='ignore'):
            if line.startswith('########## ROUND'):
                if cur:
                    rounds.append(cur)
                    cur = []
                continue
            if line.startswith('=== tenon realworld'):
                stack, scenario = 'tenon', None
            elif line.startswith('=== springboot4 realworld'):
                stack, scenario = 'springboot4', None
            elif line.startswith('--- scenario='):
                scenario = re.search(r'scenario=(\w+)', line).group(1)
            elif line.startswith('RESULT '):
                m = re.search(r'c=(\d+).*?qps=([\d.]+).*?throughput=([\d.]+)MB/s.*?p99=([\d.]+)ms', line)
                if m and stack and scenario:
                    cur.append((stack, scenario, int(m.group(1)),
                                float(m.group(2)), float(m.group(3)), float(m.group(4)),
                                'errors=0' in line or 'errors=0 ' in line or bool(re.search(r'errors=0\b', line))))
        if cur:
            rounds.append(cur)
    return rounds

def main():
    rounds = parse(sys.argv[1:])
    if not rounds:
        print('no RESULT lines found', file=sys.stderr)
        return 1
    # Aggregate by (scenario, concurrency, stack) across rounds, using median QPS.
    buckets = {}
    errors = {}
    for r in rounds:
        for stack, scenario, c, qps, mbps, p99, ok in r:
            buckets.setdefault((scenario, c, stack), []).append((qps, mbps, p99))
            errors.setdefault((scenario, c, stack), []).append(ok)
    scenarios = sorted({k[0] for k in buckets})
    concs = sorted({k[1] for k in buckets})
    for s in scenarios:
        print(f'=== scenario={s} ({len(rounds)} round(s), median) ===')
        print(f'{"c":>4} | {"Tenon QPS":>10} {"P99":>7} {"MB/s":>7} | '
              f'{"SB4 QPS":>10} {"P99":>7} {"MB/s":>7} | {"SB4/Tenon":>9}')
        for c in concs:
            t = buckets.get((s, c, 'tenon'), [])
            b = buckets.get((s, c, 'springboot4'), [])
            if not t or not b:
                continue
            tq = statistics.median(x[0] for x in t)
            tp = statistics.median(x[2] for x in t)
            tm = statistics.median(x[1] for x in t)
            bq = statistics.median(x[0] for x in b)
            bp = statistics.median(x[2] for x in b)
            bm = statistics.median(x[1] for x in b)
            bad = [k for k in [(s,c,'tenon'),(s,c,'springboot4')] if not all(errors[k])]
            flag = ' ERR' if bad else ''
            print(f'{c:>4} | {tq:>10,.0f} {tp:>6.2f}m {tm:>7.2f} | '
                  f'{bq:>10,.0f} {bp:>6.2f}m {bm:>7.2f} | {bq/tq:>8.2f}x{flag}')
    return 0

if __name__ == '__main__':
    sys.exit(main())
