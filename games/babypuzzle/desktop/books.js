const books = [
  {
    "title": "池塘火烈鸟",
    "file": "shongololos-shoes.jpg",
    "x": 0,
    "name": "Shongololo’s shoes",
    "art": "Megan Lötter",
    "author": "Jacqui L’Ange",
    "url": "https://bookdash.org/books/shongololos-shoes/",
    "original": "https://bookdash.org/wp-content/uploads/2016/03/shongololos-shoes_english_20160323_Page_10.jpg"
  },
  {
    "title": "狐狸吃西瓜",
    "file": "foxy-joxy-plays-a-trick.jpg",
    "x": 1,
    "name": "Foxy Joxy Plays a Trick",
    "art": "Mdu Ntuli",
    "author": "Nahida Esmail",
    "url": "https://bookdash.org/books/foxy-joxy-plays-a-trick/",
    "original": "https://bookdash.org/wp-content/uploads/2017/03/foxy-joxy-plays-a-trick_english_20170320_page7.jpg"
  },
  {
    "title": "花间小蜜蜂",
    "file": "oumas-amazing-flowers.jpg",
    "x": 0,
    "name": "Ouma’s amazing flowers",
    "art": "Amber Tak",
    "author": "Laurie Janey",
    "url": "https://bookdash.org/books/oumas-amazing-flowers/",
    "original": "https://bookdash.org/wp-content/uploads/2023/11/oumas-amazing-flowers_en_20231101_page7-scaled.jpg"
  },
  {
    "title": "调皮的橘猫",
    "file": "come-back-cat.jpg",
    "x": 1,
    "name": "Come back, cat!",
    "art": "Karen Lilje",
    "author": "Nicola Rijsdijk",
    "url": "https://bookdash.org/books/come-back-cat/",
    "original": "https://bookdash.org/wp-content/uploads/2014/07/come-back-cat_english_interior-spreads_201409099.jpg"
  },
  {
    "title": "小鸡跳舞",
    "file": "the-fish-and-chickens-wedding.jpg",
    "x": 1,
    "name": "The fish and chicken’s wedding",
    "art": "Siyasanga Madyibi",
    "author": "Madoda Ndlakuse",
    "url": "https://bookdash.org/books/the-fish-and-chickens-wedding/",
    "original": "https://bookdash.org/wp-content/uploads/2017/03/the-fish-and-chickens-wedding_en_20180405_page-9.jpg"
  },
  {
    "title": "大象宝宝",
    "file": "monkey-business.jpg",
    "x": 1,
    "name": "Monkey business",
    "art": "Brice Reignier",
    "author": "Magriet Kruger",
    "url": "https://bookdash.org/books/monkey-business/",
    "original": "https://bookdash.org/wp-content/uploads/2023/10/monkey-business_en_20231025_page12-1-scaled.jpg"
  },
  {
    "title": "小狮子",
    "file": "lions-are-always-brave.jpg",
    "x": 0,
    "name": "Lions are Always Brave",
    "art": "Carlos Amato",
    "author": "Daniel Browde",
    "url": "https://bookdash.org/books/lions-are-always-brave/",
    "original": "https://bookdash.org/wp-content/uploads/2019/02/lions-are-always-brave_en_20190114_page6.jpg"
  },
  {
    "title": "森林散步",
    "file": "katiitis-song.jpg",
    "x": 1,
    "name": "Katiiti’s Song",
    "art": "Mary Marble",
    "author": "Philippa Kabali-Kagwa",
    "url": "https://bookdash.org/books/katiitis-song/",
    "original": "https://bookdash.org/wp-content/uploads/2016/09/katiitis-song_english_20160910_Page_06.jpg"
  },
  {
    "title": "河马的蝴蝶结",
    "file": "hippo-wants-to-dance.jpg",
    "x": 1,
    "name": "Hippo Wants to Dance",
    "art": "Megan Andrews",
    "author": "Sam Beckbessinger",
    "url": "https://bookdash.org/books/hippo-wants-to-dance/",
    "original": "https://bookdash.org/wp-content/uploads/2016/03/hippo-wants-to-dance_english_20160324_Page_13.jpg"
  },
  {
    "title": "粉红海葵",
    "file": "ann-nem-oh-nee-finds-adventure.jpg",
    "x": 0,
    "name": "Ann-Nem-Oh-Nee finds Adventure",
    "art": "Jessica Bosworth Smith",
    "author": "Matthew Griffiths",
    "url": "https://bookdash.org/books/ann-nem-oh-nee-finds-adventure/",
    "original": "https://bookdash.org/wp-content/uploads/2018/03/ann-nem-oh-nee-finds-adventure_en_20180329_page_5-1.jpg"
  },
  {
    "title": "小鱼洗澡",
    "file": "the-fish-that-couldnt-swim.jpg",
    "x": 0,
    "name": "The fish that couldn’t swim",
    "art": "Thulisizwe Mamba",
    "author": "Sarah Gaylard",
    "url": "https://bookdash.org/books/the-fish-that-couldnt-swim/",
    "original": "https://bookdash.org/wp-content/uploads/2018/05/the-fish-that-couldnt-swim_en_20181215_page7-scaled.jpg"
  },
  {
    "title": "草地小羊",
    "file": "little-goat.jpg",
    "x": 1,
    "name": "Little Goat",
    "art": "Nicola Anne Smith",
    "author": "Mirna Lawrence",
    "url": "https://bookdash.org/books/little-goat/",
    "original": "https://bookdash.org/wp-content/uploads/2017/02/little-goat_english_20170208_page4.jpg"
  },
  {
    "title": "树懒爬树",
    "file": "sleepy-mr-sloth.jpg",
    "x": 1,
    "name": "Sleepy Mr Sloth",
    "art": "Graham Paterson",
    "author": "Paul Kennedy",
    "url": "https://bookdash.org/books/sleepy-mr-sloth/",
    "original": "https://bookdash.org/wp-content/uploads/2014/07/sleepy-mr-sloth_interior-spreads_201411115.jpg"
  },
  {
    "title": "花园里的爷爷",
    "file": "grandpa-farouks-garden.jpg",
    "x": 1,
    "name": "Grandpa Farouk’s Garden",
    "art": "Sam van Riet",
    "author": "Matthew Kalil",
    "url": "https://bookdash.org/books/grandpa-farouks-garden/",
    "original": "https://bookdash.org/wp-content/uploads/2018/07/grandpa-farouk_en_page5-scaled.jpg"
  },
  {
    "title": "小鼠探险",
    "file": "a-house-for-mouse.jpg",
    "x": 1,
    "name": "A house for Mouse",
    "art": "Amy Richards (Uzzell)",
    "author": "Michele Fry",
    "url": "https://bookdash.org/books/a-house-for-mouse/",
    "original": "https://bookdash.org/wp-content/uploads/2014/09/a-house-for-mouse_interior-spreads_201409089.jpg"
  },
  {
    "title": "野餐时间",
    "file": "little-ants-big-plan.jpg",
    "x": 0,
    "name": "Little Ant’s Big Plan",
    "art": "Steven McKimmie",
    "author": "Candice Dingwall",
    "url": "https://bookdash.org/books/little-ants-big-plan/",
    "original": "https://bookdash.org/wp-content/uploads/2015/07/little-ants-big-plan_20150712_Page_06.jpg"
  },
  {
    "title": "谁的蛋",
    "file": "egg.jpg",
    "x": 1,
    "name": "Egg",
    "art": "Megan Naudé",
    "author": "Mirna Lawrence",
    "url": "https://bookdash.org/books/egg/",
    "original": "https://bookdash.org/wp-content/uploads/2020/11/egg_en_20201023_page7-scaled.jpg"
  },
  {
    "title": "企鹅聚会",
    "file": "feathered-friends.jpg",
    "x": 0.48,
    "name": "Feathered Friends",
    "art": "Daniela Hammond",
    "author": "Jacqui L’Ange",
    "url": "https://bookdash.org/books/feathered-friends/",
    "original": "https://bookdash.org/wp-content/uploads/2018/01/feathered-friends_20180117_page7.jpg"
  },
  {
    "title": "树上的鸟巢",
    "file": "the-best-nest.jpg",
    "x": 1,
    "name": "The Best Nest",
    "art": "Megan Naudé",
    "author": "Crystal Warren",
    "url": "https://bookdash.org/books/the-best-nest/",
    "original": "https://bookdash.org/wp-content/uploads/2021/10/the-best-nest_en_20210929_page5-scaled.jpg"
  },
  {
    "title": "青蛙伸懒腰",
    "file": "how-do-you-sleep.jpg",
    "x": 1,
    "name": "How do you sleep?",
    "art": "Alex Latimer",
    "author": "Diane Awerbuck",
    "url": "https://bookdash.org/books/how-do-you-sleep/",
    "original": "https://bookdash.org/wp-content/uploads/2022/05/how-do-you-sleep_en_20220520_page7-scaled.jpg"
  }
]