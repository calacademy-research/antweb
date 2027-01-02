$(function() {


// MENUS
// To be reworked at a later design phase

var activeMenuL1;

$('#navigation').mouseleave(function() {
    closeL1Menu();
});

$('.menu_l1').click(function(e) {

    // toggle l1 menu state
    if(activeMenuL1 && $(this).data('submenu')==activeMenuL1) {
        // close all menus
        closeL1Menu();
    } else {
        // show menu
        openMenuL1($(this).data('submenu'));

        // manage l1 menu highlight
        $('.menu_l1').removeClass('highlight');
        $(this).addClass('highlight');
    }
});

function openMenuL1(menu) {
    // hide all submenus
    $('.subnav').hide();

    // set the active l1 menu
    activeMenuL1 = menu;

    // show the submenu
    $('#'+menu).toggle();

    // show the subnavigation element
    if($('#subnavigation').is(":hidden")) {
        $('#subnavigation').slideToggle(150);
    }
}

function closeL1Menu() {
    // reset all menus
    activeMenuL1 = null;
    $('#subnavigation').slideUp(150);
    $('.menu_l1').removeClass('highlight');
    $("#accordion ul").slideUp();
}



// From *Josh Dec 2015
//$(".show_items a").append("<a class='more'> (show more)</a>");
//$(".country_list .more, .region_items .more").remove();

//$(".show_items .more").click(function() {
//    var target = $(this).parent();
//    // close parent sibling menus
//    var parent = target.parents("ul").not("#accordion");
//    $("#accordion ul").not(parent).slideUp();

//    // show children
//    if (target.next().is(':hidden')) {
//        target.next().slideDown();
//    } else {
//        target.next().slideUp();
//    }    
//}); 




// ACCORDION
// used for sub menus

// From *Josh Dec 2015.  Commented out the following...
$("#accordion a").click(function() {
    // close parent sibling menus
    var parent = $(this).parents("ul").not("#accordion");
    $("#accordion ul").not(parent).slideUp()//;

    // show children
    if ($(this).next().is(':hidden')) {
        $(this).next().slideDown();
    } else {
        $(this).next().slideUp();
    }    
}); 








  var msie6 = false; // $.browser was removed from jQuery; IE6 is long gone
  if (!msie6) {
   if ($('#page_context').length>0) {
    var top = $('#page_context').offset().top - parseFloat($('#page_context').css('margin-top').replace(/auto/, 0));
    $(window).scroll(function (event) {
      var y = $(this).scrollTop();
      if (y >= top) {
        // $('#page_context').addClass('fixed');
        $("#footer").addClass('bump');
      } else {
        // $('#page_context').removeClass('fixed');
        $("#footer").removeClass('bump');
      }
    });
   }
  }

    if ($('.container.home').length>0) {
        // Favorite photos of AntWeb's curators, chosen by Brian Fisher on 27 Dec 2026 (D-722); each is 2,200 px wide or
        // more. Files: web/image/home/<specimen>.jpg, made from the TIFF of the specimen's image page. focus: which part
        // of the photo's height stays in view (background-position), so that the head is not cut.
        var homePhotos = [
            {specimen: "cbumagent41947", imageId: 319236, genus: "cylindromyrmex", species: "tdf01", focus: "45%"},
            {specimen: "casent0235699", imageId: 81623, genus: "strumigenys", species: "afrc-tz11", focus: "45%"},
            {specimen: "casent0281511", imageId: 207034, genus: "gnamptogenys", species: "acuminata", focus: "30%"},
            {specimen: "casent0249724", imageId: 96015, genus: "iridomyrmex", species: "lividus", focus: "35%"},
            {specimen: "cbumagent41869", imageId: 320304, genus: "sericomyrmex", species: "parvulus_nr", focus: "30%"},
            {specimen: "casent0012695", imageId: 276849, genus: "aphaenogaster", species: "sahafina", focus: "12%"},
            {specimen: "cbumagent41750", imageId: 319224, genus: "thaumatomyrmex", species: "tdf01", focus: "30%"},
            {specimen: "casent0281141", imageId: 116697, genus: "opisthopsis", species: "haddoni", focus: "15%"},
            {specimen: "casent0094780", imageId: 77698, genus: "tetramorium", species: "pulcherrimum", focus: "45%"},
            {specimen: "casent0281792", imageId: 108985, genus: "acanthomyrmex", species: "laevis", focus: "30%"},
            {specimen: "cbumagent41739", imageId: 320018, genus: "pseudomyrmex", species: "tdf05", focus: "50%"},
            {specimen: "casent0264380", imageId: 121355, genus: "lepisiota", species: "elegantissima", focus: "12%"}
        ];

        // one photo a day, in turn (the visitor's own date)
        var now = new Date();
        var homePhoto = homePhotos[Math.floor((now.getTime() - now.getTimezoneOffset() * 60000) / 86400000) % homePhotos.length];
        // The photo is placed by antweb.css (.container.home::before).
        var homeBox = $('.container.home')[0];
        homeBox.style.setProperty('--home-photo', 'url("' + new URL('image/home/' + homePhoto.specimen + '.jpg', document.baseURI).href + '")');
        homeBox.style.setProperty('--home-focus', homePhoto.focus);
        var homeGenus = homePhoto.genus.charAt(0).toUpperCase() + homePhoto.genus.slice(1);
        $("#specimen_link").prop('href', "https://www.antweb.org/bigPicture.do?imageId=" + homePhoto.imageId);
        $('#the_specimen').text(homePhoto.specimen);
        $("#species_link").prop('href', "https://www.antweb.org/images.do?rank=species&genus=" + encodeURIComponent(homePhoto.genus) + "&name=" + encodeURIComponent(homePhoto.species) + "&project=allantwebants");
        $('#the_species').text(homeGenus + " " + homePhoto.species);
    }

    var m_names = new Array("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December");
    var d = new Date();
    var curr_date = d.getDate();
    var curr_month = d.getMonth();
    var curr_year = d.getFullYear();
    var today_is = curr_date + " " + m_names[curr_month] + " " + curr_year;
    $(".today").html(today_is);
    $(".year").html(curr_year);

    $(".numbers").each(function() {
        $(this).parseNumber({format:"#,###", locale:"us"});
        $(this).formatNumber({format:"#,###", locale:"us"});
    });

//    if ($('#cite').length>0) {
        var for_print = $("#for_print").val();
        var for_web = $("#for_web").val();
        $("#cite_print").html(for_print);
        $("#cite_web").html(for_web);
        // a page without these fields (lists of places, numbers, views of a search): its address, as text
        if (for_web === undefined) $("#cite_web").text("URL: " + window.location.href.split("#")[0]);
        if ($('#extra_copyright').length>0) {
            var extra_copyright = $("#extra_copyright").val();
            $("#cite_copyright").html(extra_copyright);
        }
//    }

    if (!$('#next_in_taxon').text().length>0) {
        $('.lower_gradient').css('height', '30px');
    }
    var totalcount = $("#imaged_taxa_count").val();
    $("#imaged_taxa").html(totalcount);

    $('.curator_login').click(function(event) {
        if ($('#login_form').is(':visible')) { 
            $('#login_form').hide();
            $('#login_username').blur();
        } else {
            $('#login_form').show();
            $('#login_username').focus();
        }
    });

    $('#cite').click(function(event) {
        if ($('#citation_overlay').is(':visible')) { 
            $('#citation_overlay').hide();
        } else {
            $('#citation_overlay').show();
        }
    });

    $('#close_citation_overlay').click(function(event) {
        $('#citation_overlay').hide();
    });

    $('.ue_link').click(function(){
        // if ($('.ue_content').is(':visible')) { 
        //    $('.ue_content').fadeOut(400);
        // }
        $(this).next('.ue_content').fadeIn(400);
    });

    $('#download_data').click(function(event) {
        if ($('#download_data_overlay').is(':visible')) { 
            $('#download_data_overlay').hide();
        } else {
            $('#download_data_overlay').show();
        }
    });

    $('#close_download_data').click(function(event) {
        $('#download_data_overlay').hide();
        $(".tool_label").removeClass("tool_label_selected");
    });

    $('.slide').each(function() {
        $(this).hover(
        function() {
            $(this).find('.hover').show();
        },
        function() {
            $(this).find('.hover').hide();
        })
    });




    $('#project_images').click(function(event) {
        if ($('#proj_list').is(':visible')) { 
            $('#proj_list').hide();
        }
        if ($('#proj_images').is(':visible')) { 
            $('#proj_images').hide();
        } else {
            $('#proj_images').show();
        }
    });

    $('#project_list').click(function(event) {
        if ($('#proj_images').is(':visible')) { 
            $('#proj_images').hide();
        }
        if ($('#proj_list').is(':visible')) { 
            $('#proj_list').hide();
        } else {
            $('#proj_list').show();
        }
    });

    $('.proj_taxon').mouseleave(function(event) {
        $('.proj_taxon').delay(1000).fadeOut();
    });

    $('#pfg_choices').mouseleave(function(event) {
        $('#pfg_choices').delay(1000).fadeOut();
    });

    $('#project_fg').click(function(event) {
        if ($('#pfg_choices').is(':visible')) { 
            $('#pfg_choices').hide();
        } else {
            // under its button; moved left where it would leave a narrow screen
            var fgMenu = $('#pfg_choices').css('left', '').show();
            var fgOver = fgMenu[0].getBoundingClientRect().right + 4 - document.documentElement.clientWidth;
            if (fgOver > 0) fgMenu.css('left', (-fgOver) + 'px');
        }
    });

    $('#change_view').click(function(event) {
        if ($('#view_choices').is(':visible')) { 
            $('#view_choices').hide();
        } else {
            // var theWidth = $('#change_view').width() + 7;
            // $('#view_choices').width(theWidth);
            $('#view_choices').show();
        }
    });

    $('#view_choices').mouseleave(function(event) {
        $('#view_choices').delay(1000).fadeOut();
    });

    // The menus size themselves to their entries (antweb.css, 2026-12-21); until then each was made as wide as the
    // word beside it, so "Major/Soldier" and "(Myrmothrix)" ran over the border or were cut.
    $('#change_thumbs').click(function(event) {
        if ($('#thumb_choices').is(':visible')) { 
            $('#thumb_choices').hide();
        } else {
            $('#thumb_choices').show();
        }
    });
    $('#thumb_choices').mouseleave(function(event) {
        $('#thumb_choices').delay(1000).fadeOut();
    });

    $('#change_status').click(function(event) {
        if ($('#status_choice').is(':visible')) { 
            $('#status_choice').hide();
        } else {
            // var theWidth = $('#change_thumbs').width() + 7;
            // $('#status_choice').width(theWidth);
            $('#status_choice').show();
        }
    });
    $('#status_choice').mouseleave(function(event) {
        $('#status_choice').delay(1000).fadeOut();
    });
    

    $('#change_caste').click(function(event) {
        if ($('#caste_choices').is(':visible')) { 
            $('#caste_choices').hide();
        } else {
            $('#caste_choices').show();
        }
    });
    // the word "Caste:" opens the menu too (the help page is behind the "?" beside it)
    $('#caste_label').click(function(event) {
        $('#change_caste').click();
    });
    $('#caste_choices').mouseleave(function(event) {
        $('#caste_choices').delay(1000).fadeOut();
    });

    $('#change_subgenera').click(function(event) {
        if ($('#subgenera_choices').is(':visible')) { 
            $('#subgenera_choices').hide();
        } else {
            $('#subgenera_choices').show();
        }
    });
    $('#subgenera_choices').mouseleave(function(event) {
        $('#subgenera_choices').delay(1000).fadeOut();
    });

});

function loadTabData(url,data) {
    $('#tab_data').attr('src', url + "/" + data);
}

// (loadSearchResultsData, the Download Data popup of the search results, is gone since 2026-12-21: the Download
// button of a search is a link to its file, advancedSearch.do?...&output=download.)

function changeThumbView(t,params) {
    $.cookie('thumbs', t, { path: '/', expires: 5*365 });
    window.location = params; 
}

function changeCasteView(t,params) {
    $.cookie('caste', t, { path: '/', expires: 5*365 });
    window.location = params; 
}


function showRatioOverlay(id,ss,ns) {
    if ($('#'+id+'').is(':visible')) {
        $('#'+id+'').hide();
        $('#'+ns+'').data("slideshow").stop();
    } else {
    $('.ratio_overlay').hide();
    $('#'+id+'').show();
    $('#'+ns+'').tabs("#"+ss+" > div", {
        effect: 'default',
        autopause: true,
        rotate: true
    }).slideshow( {interval: 1000} );
    $('#'+ns+'').data("slideshow").stop();
    $('#'+ns+'').data("slideshow").play();
    }
}

function runSlideshow(ns) {
    $('#'+ns+'').data("slideshow").play();
}

function hideRatioOverlay(id,ss,ns) {
    $('#'+id+'').hide();
    $('#'+ns+'').data("slideshow").stop();
}

