
# To be execute:
#   python3 clearDisk.py

"""Deletes old Tomcat log files inside the antweb container: dated logs 7 to 14 days old and numbered copies
(log.3 to log.9) under /usr/local/tomcat/logs/. Run every night at 21:00 by bin/admin.sh (container cron, as root).
Also deletes generated download files (cleanDownloadFiles, below). Never walks the app's own web/log (managed by logrotate, docker/antweb/logrotate.conf) or extracts/ (the data
extracts of dataExtract.do, removed by the application), and never follows or deletes symbolic links. Docs: docs/architecture-overview.md (logs). Test: tests/unit/test_clear_disk.py.
"""

import os
#from shutil import copyfile
import shutil
from datetime import date
import datetime as DT
import math

#inDir = '/Users/mark/mark/media/assorted/'
#inDir = '/Volumes/ReSeagate/Final\ Cut\ Libraries/'
inDirs = [
    '/usr/local/tomcat/logs/' \
 # , '/usr/local/tomcat/logs/detail' \
  ]

# Never walked: the app's own web/log (host ./logs/web, mounted at
# /usr/local/antweb/web/log), which tomcat owns and logrotate manages
# (docker/antweb/logrotate.conf), and extracts (host ./logs/extracts): the data
# extracts of dataExtract.do, which the application removes itself after 30 days
# (DataExtractFiles.java). Links are never followed or deleted.
SKIP_DIRS = {'web', 'extracts'}

# Never deleted, wherever met: the archived AntCat files, <yyyyMMdd-HH:mm:ss>-worldants.txt, one for every AntCat
# file AntWeb loaded. They are the record of taxonomic changes and are kept for good (Brian Fisher, 2026-12-24;
# docs/antcat-archive-retention.md). Their own folder is not in any list of this script; this is a second lock.
# Test: tests/unit/test_antcat_archive_kept.py.
def isAntcatArchive(name):
    return name.lower().endswith('-worldants.txt')

# -------------------------------------------------------------

def walkLogs(directory):
    """(dirpath, name) of the regular files under directory, skipping SKIP_DIRS at its top
    and any symbolic link (to a folder or a file)."""
    top = os.path.normpath(directory)
    for dirpath, dirnames, files in os.walk(top, followlinks=False):
        keep = []
        for d in dirnames:
            if os.path.normpath(dirpath) == top and d in SKIP_DIRS:
                continue
            if os.path.islink(os.path.join(dirpath, d)):
                continue
            keep.append(d)
        dirnames[:] = keep
        for name in files:
            path = os.path.join(dirpath, name)
            if os.path.islink(path) or not os.path.isfile(path):
                continue
            yield dirpath, name

def findFiles(directory):
    print("\nFinding files in " + directory)
    for dirpath, name in walkLogs(directory):
        if isAntcatArchive(name): continue
        if isLogOlderThan(name) or isNumberedLogFile(name):
            deleteFile(dirpath, name)

def isNumberedLogFile(name):
    #print("fileOlderThan name:" + name)
    if 'log.9' in name or 'log.8' in name or 'log.7' in name or 'log.6' in name \
      or 'log.5' in name or 'log.4' in name or 'log.3' in name: 
      #print("Numbered log file:" + name)
      return True
    return False  
    #if 'log.2' in name: return True  #including this would match with _log.2020

    #today = date.today()
    #d4 = today.strftime("%Y-%m-%d")
    #print("d4 =", d4)

def isLogOlderThan(name):
    if not ".log" in name.lower() and not ".txt" in name.lower(): return False

    today = DT.date.today()
    daysAgo7 = today - DT.timedelta(days=7)
    daysAgo8 = today - DT.timedelta(days=8)
    daysAgo9 = today - DT.timedelta(days=9)
    daysAgo10 = today - DT.timedelta(days=10)
    daysAgo11 = today - DT.timedelta(days=11)
    daysAgo12 = today - DT.timedelta(days=12)
    daysAgo13 = today - DT.timedelta(days=13)
    daysAgo14 = today - DT.timedelta(days=14)

    if str(daysAgo7) in name or str(daysAgo8) in name or str(daysAgo9) in name \
      or str(daysAgo10) in name or str(daysAgo11) in name or str(daysAgo12) in name \
      or str(daysAgo13) in name or str(daysAgo14) in name \
      : 
      #print("Over a week ago by name:" + name)
      return True
    else:
      pass #print("NO! weekago" + str(weekAgo) + " is NOT in name:" + name)
    #print("week ago:", weekAgo)
    return False

def deleteFile(dirpath, name):
	inFile = os.path.join(dirpath, name)
	#print('delete ' + inFile)
	try:
	  if not os.path.islink(inFile):
	    os.remove(inFile)
	except OSError as e:
	  print ('Not deleted:' + name + ' ' + str(e))

def getSize(start_path = '.'):
    total_size = 0
    for dirpath, name in walkLogs(start_path):
        try:
            total_size += os.path.getsize(os.path.join(dirpath, name))
        except OSError:
            pass
    return total_size

def convertSize(size_bytes):
   if size_bytes == 0:
       return "0B"
   size_name = ("B", "KB", "MB", "GB", "TB", "PB", "EB", "ZB", "YB")
   i = int(math.floor(math.log(size_bytes, 1024)))
   p = math.pow(1024, i)
   s = round(size_bytes / p, 2)
   return "%s %s" % (s, size_name[i])          
          
def purgeOldBakDir():
    today = DT.date.today()
    
    # If in April or later, will delete prior year's backup data.
    manyMoons = today - DT.timedelta(15*365/12)    
    year = today.strftime("%Y")
    oldYear = int(year) - 1
    if str(oldYear) in str(manyMoons):
      oldDir = '/usr/local/antweb/web/log/bak/' + str(oldYear)
      print("Deleting oldDir:" + oldDir)
      try:
        shutil.rmtree(oldDir)
      except FileNotFoundError:
        print ("file not found:" + oldDir)
      except OSError as e:
        print ("not deleted:" + oldDir + " " + str(e))
# -----------------------------          

# Generated download files (2026-12-23, Brian Fisher: "delete the leftover generated files that visitors made on 22
# and 23 December"): the files the Download of a taxon page and the old Download Data box of a search write and link
# by address. Deleted here every night, as the application does at start-up and at each download
# (src/.../util/DownloadFiles.java, the same four patterns; tests/unit/test_downloads_need_login.py compares them):
# every .txt of specimenData (generated files and cached pages) and every ...search.txt of search once older than a
# day, as the application always cleaned them, and a file a visitor's download left, whatever its age. Only in these
# two folders, never a link, never a subfolder, nothing else.
DOWNLOAD_DIRS = ['/usr/local/antweb/web/data/specimenData', '/usr/local/antweb/web/data/search']
USER_FILE = r'^\d{8}-\d{6}-(\d{1,9})-.*-[0-9a-f]{32}\.txt$'
SEARCH_FILE = r'^\d{4}-\d\d-\d\d \d\d:\d\d:\d\d-(\d{1,9})-?(?:[0-9a-f]{32})?search\.txt$'
VISITOR_FILE = r'^(?:tmp-[0-9a-f]{32}-)?\d{8}-visitor-.*\.txt$'
TEMP_FILE = r'^tmp-[0-9a-f]{32}-.*\.txt$'

def deletesDownloadFile(folder, name, olderThanADay):
    """folder: 'specimenData' or 'search' (the last part of the folder's path)."""
    import re
    if '/' in name or '\\' in name or '..' in name: return False
    if isAntcatArchive(name): return False
    if folder == 'specimenData':
        if re.match(VISITOR_FILE, name): return True
        # every .txt of the folder after a day (generated files and cached pages alike), as it was always cleaned
        return name.endswith('.txt') and olderThanADay
    if folder == 'search':
        return name.endswith('search.txt') and olderThanADay
    return False

def cleanDownloadFiles(dirs=None):
    import time
    removed = 0
    cutoff = time.time() - 24 * 60 * 60
    for directory in (DOWNLOAD_DIRS if dirs is None else dirs):
        folder = os.path.basename(os.path.normpath(directory))
        try:
            names = os.listdir(directory)
        except OSError:
            continue
        for name in names:
            path = os.path.join(directory, name)
            if os.path.islink(path) or not os.path.isfile(path): continue
            try:
                if deletesDownloadFile(folder, name, os.path.getmtime(path) < cutoff):
                    os.remove(path)
                    removed += 1
            except OSError as e:
                print('Not deleted:' + name + ' ' + str(e))
    return removed

def main():
  print('Running clearDisk.py.' + "\n")
  purgeOldBakDir()
  print('Generated download files removed: ' + str(cleanDownloadFiles()))

  for inDir in inDirs:
    beforeBytes = getSize(inDir)
    findFiles(inDir)
    afterBytes = getSize(inDir)
    print("dir:" + inDir + " before:" + str(convertSize(beforeBytes)) + " afterBytes:" + str(convertSize(afterBytes)) + "M")

  print('\n')

if __name__ == '__main__':
  main()
